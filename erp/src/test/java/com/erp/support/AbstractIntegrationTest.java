package com.erp.support;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boots the REAL application (Flyway + Hibernate validate + Security) against a throw-away PostgreSQL 16 container.
 * One container is shared by all *IT classes. Tests are skipped automatically when Docker is not available.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
public abstract class AbstractIntegrationTest {

    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        r.add("spring.datasource.username", POSTGRES::getUsername);
        r.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @LocalServerPort
    protected int port;

    protected Api api;
    protected String admin;   // JWT of the seeded SUPER_ADMIN

    @BeforeEach
    void connect() {
        api = new Api("http://localhost:" + port);
        admin = login("admin", "Admin@123");
    }

    // ------------------------------------------------------------------ helpers
    protected static String uid() {
        return UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    protected String login(String username, String password) {
        Api.Res r = api.post("/api/auth/login", null, Map.of("username", username, "password", password));
        assertThat(r.status()).as("login " + username + ": " + r).isEqualTo(200);
        return r.get("token").asText();
    }

    protected Api.Res expect(Api.Res r, int status) {
        assertThat(r.status()).as(r.toString()).isEqualTo(status);
        return r;
    }

    protected long createSupplier() {
        return expect(api.post("/api/master/suppliers", admin, Map.of("code", "SUP-" + uid(), "name", "Test Supplier " + uid())), 201).id();
    }

    protected long createCustomer() {
        return expect(api.post("/api/master/customers", admin, Map.of("code", "CUS-" + uid(), "name", "Test Customer " + uid())), 201).id();
    }

    protected long createWarehouse() {
        return expect(api.post("/api/master/warehouses", admin, Map.of("code", "WH-" + uid(), "name", "Test Warehouse")), 201).id();
    }

    protected long createProduct(int purchasePrice, int sellingPrice, int taxPercent) {
        return expect(api.post("/api/master/products", admin, Map.of("code", "PRD-" + uid(), "name", "Test Product " + uid(),
                "purchasePrice", purchasePrice, "sellingPrice", sellingPrice, "taxPercent", taxPercent,
                "minStockLevel", 0, "reorderLevel", 0)), 201).id();
    }

    protected static Map<String, Object> line(long productId, int qty, int price, int tax) {
        return Map.of("productId", productId, "quantity", qty, "unitPrice", price, "taxPercent", tax);
    }

    /** Stock row of one product in one warehouse. */
    protected JsonNode stock(long productId, long warehouseId) {
        Api.Res r = expect(api.get("/api/inventory/stock?productId=" + productId + "&warehouseId=" + warehouseId, admin), 200);
        assertThat(r.get("content")).as("stock rows for product " + productId).hasSize(1);
        return r.get("content").get(0);
    }

    protected List<JsonNode> ledger(long productId) {
        Api.Res r = expect(api.get("/api/inventory/ledger?productId=" + productId + "&size=200", admin), 200);
        return java.util.stream.StreamSupport.stream(r.get("content").spliterator(), false).toList();
    }

    /** Adds stock through the official adjustment document. */
    protected void addStock(long productId, long warehouseId, int qty) {
        expect(api.post("/api/inventory/adjustments", admin, Map.of("warehouseId", warehouseId, "reason", "test opening stock",
                "items", List.of(Map.of("productId", productId, "quantityChange", qty)))), 201);
    }
}
