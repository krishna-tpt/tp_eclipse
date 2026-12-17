package com.erp;

import com.erp.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityIT extends AbstractIntegrationTest {

    private String userWithRole(String role) {
        String username = role.toLowerCase() + "_" + uid().toLowerCase();
        expect(api.post("/api/users", admin, Map.of("username", username, "password", "Passw0rd!x", "fullName", role + " user", "roles", List.of(role))), 201);
        return username;
    }

    @Test
    void loginSucceedsWithCorrectCredentials_andFailsOtherwise() {
        var ok = expect(api.post("/api/auth/login", null, Map.of("username", "admin", "password", "Admin@123")), 200);
        assertThat(ok.get("token").asText()).isNotBlank();
        assertThat(ok.get("roles").toString()).contains("SUPER_ADMIN");
        expect(api.post("/api/auth/login", null, Map.of("username", "admin", "password", "wrong-password")), 401);
        expect(api.post("/api/auth/login", null, Map.of("username", "nobody", "password", "whatever1")), 401);
    }

    @Test
    void apiRequiresAToken() {
        expect(api.get("/api/master/products", null), 401);
        expect(api.get("/api/dashboard", "not-a-real-token"), 401);
    }

    @Test
    void viewerIsReadOnly() {
        String u = userWithRole("VIEWER");
        String token = login(u, "Passw0rd!x");
        expect(api.get("/api/master/products", token), 200);
        expect(api.get("/api/dashboard", token), 200);
        expect(api.post("/api/master/products", token, Map.of("code", "X-" + uid(), "name", "Nope")), 403);
        expect(api.post("/api/users", token, Map.of("username", "x" + uid(), "password", "Passw0rd!x", "roles", List.of("VIEWER"))), 403);
    }

    @Test
    void salesStaffCanDraftButCannotApproveOrders() {
        long customer = createCustomer(), warehouse = createWarehouse(), product = createProduct(10, 20, 18);
        String staff = login(userWithRole("SALES_STAFF"), "Passw0rd!x");
        var order = expect(api.post("/api/sales/orders", staff, Map.of("customerId", customer, "warehouseId", warehouse,
                "items", List.of(line(product, 1, 20, 18)))), 201);
        expect(api.post("/api/sales/orders/" + order.id() + "/submit", staff, null), 200);
        expect(api.post("/api/sales/orders/" + order.id() + "/approve", staff, null), 403);   // only SALES_MANAGER / admins
    }

    @Test
    void onlySuperAdminCanGrantSuperAdmin() {
        String adminRoleToken = login(userWithRole("ADMIN"), "Passw0rd!x");
        expect(api.post("/api/users", adminRoleToken, Map.of("username", "evil" + uid().toLowerCase(), "password", "Passw0rd!x", "roles", List.of("SUPER_ADMIN"))), 403);
        expect(api.post("/api/users", admin, Map.of("username", "ok" + uid().toLowerCase(), "password", "Passw0rd!x", "roles", List.of("SUPER_ADMIN"))), 201);
    }

    @Test
    void logoutRevokesTheToken() {
        String token = login("admin", "Admin@123");
        expect(api.get("/api/master/products", token), 200);
        expect(api.post("/api/auth/logout", token, null), 200);
        expect(api.get("/api/master/products", token), 401);
    }

    @Test
    void deactivatedUserIsLockedOutImmediately() {
        String username = userWithRole("VIEWER");
        String token = login(username, "Passw0rd!x");
        long id = findUserId(username);
        expect(api.put("/api/users/" + id, admin, Map.of("active", false)), 200);
        expect(api.get("/api/master/products", token), 401);                                     // existing token stops working
        expect(api.post("/api/auth/login", null, Map.of("username", username, "password", "Passw0rd!x")), 401);   // cannot log in again
    }

    private long findUserId(String username) {
        for (var u : api.get("/api/users?size=500", admin).get("content")) if (u.get("username").asText().equals(username)) return u.get("id").asLong();
        throw new AssertionError("user not found " + username);
    }

    @Test
    void validationErrorsAreReturnedPerField() {
        var r = expect(api.post("/api/master/products", admin, Map.of("description", "missing code and name")), 400);
        assertThat(r.get("fieldErrors").has("code")).isTrue();
        assertThat(r.get("fieldErrors").has("name")).isTrue();
    }
}
