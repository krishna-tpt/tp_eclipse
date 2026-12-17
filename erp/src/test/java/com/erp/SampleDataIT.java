package com.erp;

import com.erp.support.AbstractIntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.ActiveProfiles;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;

/** Boots with the 'sample' profile: Flyway also loads db/sample/V1000__sample_data.sql (demo catalog, stock, users). */
@ActiveProfiles("sample")
class SampleDataIT extends AbstractIntegrationTest {

    private static final String DEMO_PASSWORD = "Demo@1234";

    private long idByCode(String path, String code) {
        for (JsonNode n : expect(api.get(path + "?q=" + code + "&size=50", admin), 200).get("content"))
            if (code.equals(n.get("code").asText())) return n.get("id").asLong();
        throw new AssertionError(code + " not found in " + path);
    }

    private long warehouse(String code) {
        for (JsonNode n : expect(api.get("/api/master/warehouses?size=100", admin), 200).get("content"))
            if (code.equals(n.get("code").asText())) return n.get("id").asLong();
        throw new AssertionError("warehouse " + code);
    }

    @Test
    void everyDemoUserCanLogInWithTheirRole() {
        Map<String, String> users = Map.of("demo_admin", "ADMIN", "purchase_mgr", "PURCHASE_MANAGER", "purchase_staff", "PURCHASE_STAFF",
                "inventory_mgr", "INVENTORY_MANAGER", "sales_mgr", "SALES_MANAGER", "sales_staff", "SALES_STAFF", "accountant", "ACCOUNTANT", "viewer", "VIEWER");
        users.forEach((username, role) -> {
            var r = expect(api.post("/api/auth/login", null, Map.of("username", username, "password", DEMO_PASSWORD)), 200);
            assertThat(r.get("roles").toString()).contains(role);
        });
        String viewer = login("viewer", DEMO_PASSWORD);
        expect(api.get("/api/master/products", viewer), 200);
        expect(api.post("/api/master/products", viewer, Map.of("code", "X-" + uid(), "name", "nope")), 403);
        // the configured admin still exists next to the demo users
        login("admin", "Admin@123");
    }

    @Test
    void sampleCatalogAndStockAlertsAreLoaded() {
        assertThat(expect(api.get("/api/master/products?q=DEMO-&size=100", admin), 200).get("totalElements").asInt()).isGreaterThanOrEqualTo(9);
        assertThat(expect(api.get("/api/master/suppliers?q=x", admin), 200).get("content")).isNotNull();

        Set<String> low = StreamSupport.stream(expect(api.get("/api/inventory/alerts/low-stock", admin), 200).spliterator(), false)
                .map(n -> n.get("productCode").asText()).collect(Collectors.toSet());
        Set<String> out = StreamSupport.stream(expect(api.get("/api/inventory/alerts/out-of-stock", admin), 200).spliterator(), false)
                .map(n -> n.get("productCode").asText()).collect(Collectors.toSet());
        assertThat(low).contains("DEMO-LAP-002", "DEMO-KEY-001", "DEMO-PEN-001");
        assertThat(out).contains("DEMO-MON-002");

        long supplier = idByCode("/api/master/suppliers", "DEMO-SUP-001");
        assertThat(expect(api.get("/api/payments/supplier-outstanding/" + supplier, admin), 200).get("outstanding").decimalValue()).isEqualByComparingTo("25000");
    }

    @Test
    void openingStockIsBackedByTheLedger() {
        Map<Long, Integer> physicalByProduct = new HashMap<>();
        for (JsonNode s : expect(api.get("/api/inventory/stock?size=500", admin), 200).get("content"))
            if (s.get("productCode").asText().startsWith("DEMO-")) physicalByProduct.merge(s.get("productId").asLong(), s.get("physicalQty").asInt(), Integer::sum);
        assertThat(physicalByProduct).hasSizeGreaterThanOrEqualTo(8);
        physicalByProduct.forEach((productId, physical) ->
                assertThat(ledger(productId).stream().mapToInt(n -> n.get("physicalChange").asInt()).sum()).as("ledger sum for product " + productId).isEqualTo(physical));
    }

    @Test
    void demoTeamCanRunASaleOnSampleStock() {
        long product = idByCode("/api/master/products", "DEMO-MOU-001"), customer = idByCode("/api/master/customers", "DEMO-CUS-001"), main = warehouse("MAIN");
        int before = stock(product, main).get("physicalQty").asInt();
        String staff = login("sales_staff", DEMO_PASSWORD), manager = login("sales_mgr", DEMO_PASSWORD), accountant = login("accountant", DEMO_PASSWORD);

        var so = expect(api.post("/api/sales/orders", staff, Map.of("customerId", customer, "warehouseId", main, "items", List.of(line(product, 10, 899, 18)))), 201);
        expect(api.post("/api/sales/orders/" + so.id() + "/submit", staff, null), 200);
        expect(api.post("/api/sales/orders/" + so.id() + "/approve", staff, null), 403);          // staff cannot approve
        expect(api.post("/api/sales/orders/" + so.id() + "/approve", manager, null), 200);
        var dc = expect(api.post("/api/sales/deliveries", manager, Map.of("salesOrderId", so.id(),
                "items", List.of(Map.of("soItemId", so.get("items").get(0).get("id").asLong(), "quantity", 10)))), 201);
        var inv = expect(api.post("/api/sales/invoices/from-delivery/" + dc.id(), accountant, Map.of()), 201);
        expect(api.post("/api/payments/customer", accountant, Map.of("customerId", customer, "invoiceId", inv.id(), "amount", inv.get("total").decimalValue(), "method", "UPI")), 201);
        assertThat(stock(product, main).get("physicalQty").asInt()).isEqualTo(before - 10);
    }
}
