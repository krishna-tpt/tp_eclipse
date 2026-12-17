package com.erp;

import com.erp.support.AbstractIntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/** "Two users selling the same stock at the same time must never produce wrong stock." */
class StockConcurrencyIT extends AbstractIntegrationTest {

    private record Order(long id, long itemId) {}

    private Order draftOrder(long customer, long wh, long product, int qty) {
        var so = expect(api.post("/api/sales/orders", admin, Map.of("customerId", customer, "warehouseId", wh, "items", List.of(line(product, qty, 100, 0)))), 201);
        expect(api.post("/api/sales/orders/" + so.id() + "/submit", admin, null), 200);
        return new Order(so.id(), so.get("items").get(0).get("id").asLong());
    }

    /** Runs all jobs at the same instant and returns their HTTP status codes. */
    private List<Integer> parallel(List<Callable<Integer>> jobs) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(jobs.size());
        CountDownLatch go = new CountDownLatch(1);
        try {
            List<Future<Integer>> futures = new ArrayList<>();
            for (Callable<Integer> j : jobs) futures.add(pool.submit(() -> { go.await(); return j.call(); }));
            go.countDown();
            List<Integer> out = new ArrayList<>();
            for (Future<Integer> f : futures) out.add(f.get());
            return out;
        } finally {
            pool.shutdown();
        }
    }

    @Test
    void parallelApprovalsNeverReserveMoreThanAvailable_andParallelDeliveriesNeverGoNegative() throws Exception {
        long wh = createWarehouse(), product = createProduct(50, 100, 0), customer = createCustomer();
        addStock(product, wh, 10);

        // 6 orders x 3 pieces against 10 pieces in stock => exactly 3 can be reserved (9), 3 must be refused
        List<Order> orders = new ArrayList<>();
        for (int i = 0; i < 6; i++) orders.add(draftOrder(customer, wh, product, 3));

        List<Integer> approvals = parallel(orders.stream().<Callable<Integer>>map(o -> () -> api.post("/api/sales/orders/" + o.id() + "/approve", admin, null).status()).toList());
        assertThat(approvals).as("only 200 / 400 are acceptable - no 409/500 from lock problems").allMatch(s -> s == 200 || s == 400);
        assertThat(approvals.stream().filter(s -> s == 200).count()).isEqualTo(3);
        JsonNode afterApprove = stock(product, wh);
        assertThat(afterApprove.get("physicalQty").asInt()).isEqualTo(10);
        assertThat(afterApprove.get("reservedQty").asInt()).isEqualTo(9);
        assertThat(afterApprove.get("availableQty").asInt()).isEqualTo(1);

        // deliver the approved ones in parallel
        List<Order> approved = new ArrayList<>();
        for (Order o : orders) if ("APPROVED".equals(api.get("/api/sales/orders/" + o.id(), admin).get("status").asText())) approved.add(o);
        assertThat(approved).hasSize(3);
        List<Integer> deliveries = parallel(approved.stream().<Callable<Integer>>map(o -> () ->
                api.post("/api/sales/deliveries", admin, Map.of("salesOrderId", o.id(), "items", List.of(Map.of("soItemId", o.itemId(), "quantity", 3)))).status()).toList());
        assertThat(deliveries).containsOnly(201);

        JsonNode end = stock(product, wh);
        assertThat(end.get("physicalQty").asInt()).isEqualTo(1);
        assertThat(end.get("reservedQty").asInt()).isEqualTo(0);
        // the immutable ledger reproduces the stock exactly
        assertThat(ledger(product).stream().mapToInt(n -> n.get("physicalChange").asInt()).sum()).isEqualTo(1);
    }

    @Test
    void parallelAdjustmentsCannotDriveStockBelowZero() throws Exception {
        long wh = createWarehouse(), product = createProduct(10, 20, 0);
        addStock(product, wh, 10);
        // 8 writers each try to remove 4 => at most 2 succeed (8 pieces), stock ends at 2
        List<Integer> results = parallel(java.util.stream.IntStream.range(0, 8).<Callable<Integer>>mapToObj(i -> () ->
                api.post("/api/inventory/adjustments", admin, Map.of("warehouseId", wh, "reason", "race " + i,
                        "items", List.of(Map.of("productId", product, "quantityChange", -4)))).status()).toList());
        assertThat(results).allMatch(s -> s == 201 || s == 400);
        assertThat(results.stream().filter(s -> s == 201).count()).isEqualTo(2);
        assertThat(stock(product, wh).get("physicalQty").asInt()).isEqualTo(2);
    }
}
