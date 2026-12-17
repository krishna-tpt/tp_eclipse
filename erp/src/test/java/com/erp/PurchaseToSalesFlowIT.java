package com.erp;

import com.erp.support.AbstractIntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** The business scenario from the requirements, end to end through the REST API and a real PostgreSQL. */
class PurchaseToSalesFlowIT extends AbstractIntegrationTest {

    private BigDecimal report(String path, String field) {
        return expect(api.get(path + "?from=2000-01-01&to=2100-01-01", admin), 200).get(field).decimalValue();
    }

    @Test
    void purchase_receive_invoice_pay_then_reserve_deliver_invoice_collect() {
        long supplier = createSupplier(), customer = createCustomer(), wh = createWarehouse();
        long product = createProduct(100, 150, 18);

        BigDecimal outBefore = report("/api/reports/gst", "netOutputTax"), inBefore = report("/api/reports/gst", "netInputTax");
        BigDecimal revBefore = report("/api/reports/profit", "netRevenue"), cogsBefore = report("/api/reports/profit", "costOfGoodsSold");

        // ---------------------------------------------------------------- PURCHASE: PO 100 -> approve
        var po = expect(api.post("/api/purchase/orders", admin, Map.of("supplierId", supplier, "warehouseId", wh,
                "items", List.of(line(product, 100, 100, 18)))), 201);
        long poId = po.id(), poItem = po.get("items").get(0).get("id").asLong();
        assertThat(po.get("total").decimalValue()).isEqualByComparingTo("11800");              // 100 x 100 + 18% GST
        expect(api.post("/api/purchase/orders/" + poId + "/submit", admin, null), 200);
        // goods cannot be received before approval
        expect(api.post("/api/purchase/grns", admin, Map.of("purchaseOrderId", poId, "referenceNo", "EARLY-" + uid(),
                "items", List.of(Map.of("poItemId", poItem, "acceptedQty", 1, "damagedQty", 0, "rejectedQty", 0)))), 400);
        expect(api.post("/api/purchase/orders/" + poId + "/approve", admin, null), 200);

        // ---------------------------------------------------------------- GRN: received 80 = accepted 75 + damaged 5, pending 20
        String challan = "CH-" + uid();
        var grn = expect(api.post("/api/purchase/grns", admin, Map.of("purchaseOrderId", poId, "referenceNo", challan,
                "items", List.of(Map.of("poItemId", poItem, "acceptedQty", 75, "damagedQty", 5, "rejectedQty", 0)))), 201);

        JsonNode s1 = stock(product, wh);
        assertThat(s1.get("physicalQty").asInt()).as("only ACCEPTED goods become stock").isEqualTo(75);
        assertThat(s1.get("damagedQty").asInt()).as("damaged tracked separately").isEqualTo(5);
        assertThat(s1.get("availableQty").asInt()).isEqualTo(75);
        var poAfter = expect(api.get("/api/purchase/orders/" + poId, admin), 200);
        assertThat(poAfter.get("status").asText()).isEqualTo("PARTIALLY_RECEIVED");
        assertThat(poAfter.get("items").get(0).get("pendingQty").asInt()).isEqualTo(20);

        // duplicate GRN + over receipt are refused and change nothing
        expect(api.post("/api/purchase/grns", admin, Map.of("purchaseOrderId", poId, "referenceNo", challan,
                "items", List.of(Map.of("poItemId", poItem, "acceptedQty", 1, "damagedQty", 0, "rejectedQty", 0)))), 400);
        expect(api.post("/api/purchase/grns", admin, Map.of("purchaseOrderId", poId, "referenceNo", "CH-" + uid(),
                "items", List.of(Map.of("poItemId", poItem, "acceptedQty", 21, "damagedQty", 0, "rejectedQty", 0)))), 400);
        assertThat(stock(product, wh).get("physicalQty").asInt()).isEqualTo(75);

        // ---------------------------------------------------------------- purchase invoice (accepted qty only) + payments
        var inv = expect(api.post("/api/purchase/invoices/from-grn/" + grn.id(), admin, Map.of("supplierInvoiceNo", "SI-" + uid())), 201);
        assertThat(inv.get("total").decimalValue()).isEqualByComparingTo("8850");              // 75 x 100 + 1350 GST
        expect(api.post("/api/purchase/invoices/from-grn/" + grn.id(), admin, Map.of("supplierInvoiceNo", "SI-" + uid())), 400);   // already invoiced

        expect(api.post("/api/payments/supplier", admin, Map.of("supplierId", supplier, "invoiceId", inv.id(), "amount", 5000, "method", "BANK_TRANSFER")), 201);
        expect(api.post("/api/payments/supplier", admin, Map.of("supplierId", supplier, "invoiceId", inv.id(), "amount", 9999, "method", "CASH")), 400);   // more than balance
        var invAfter = expect(api.get("/api/purchase/invoices/" + inv.id(), admin), 200);
        assertThat(invAfter.get("status").asText()).isEqualTo("PARTIALLY_PAID");
        assertThat(invAfter.get("balance").decimalValue()).isEqualByComparingTo("3850");
        assertThat(expect(api.get("/api/payments/supplier-outstanding/" + supplier, admin), 200).get("outstanding").decimalValue()).isEqualByComparingTo("3850");

        // ---------------------------------------------------------------- SALES: two orders, only one can be reserved
        var so1 = expect(api.post("/api/sales/orders", admin, Map.of("customerId", customer, "warehouseId", wh, "items", List.of(line(product, 50, 150, 18)))), 201);
        long so1Item = so1.get("items").get(0).get("id").asLong();
        expect(api.post("/api/sales/orders/" + so1.id() + "/submit", admin, null), 200);
        expect(api.post("/api/sales/orders/" + so1.id() + "/approve", admin, null), 200);
        JsonNode s2 = stock(product, wh);
        assertThat(s2.get("physicalQty").asInt()).isEqualTo(75);
        assertThat(s2.get("reservedQty").asInt()).isEqualTo(50);
        assertThat(s2.get("availableQty").asInt()).isEqualTo(25);                               // physical and reserved are separate

        var so2 = expect(api.post("/api/sales/orders", admin, Map.of("customerId", customer, "warehouseId", wh, "items", List.of(line(product, 30, 150, 18)))), 201);
        expect(api.post("/api/sales/orders/" + so2.id() + "/submit", admin, null), 200);
        expect(api.post("/api/sales/orders/" + so2.id() + "/approve", admin, null), 400);       // only 25 available
        assertThat(expect(api.get("/api/sales/orders/" + so2.id(), admin), 200).get("status").asText()).isEqualTo("PENDING_APPROVAL");
        assertThat(stock(product, wh).get("reservedQty").asInt()).as("failed approval must not leak a reservation").isEqualTo(50);

        // ---------------------------------------------------------------- DELIVERY: physical 25, reserved 0
        var delivery = expect(api.post("/api/sales/deliveries", admin, Map.of("salesOrderId", so1.id(),
                "items", List.of(Map.of("soItemId", so1Item, "quantity", 50)))), 201);
        JsonNode s3 = stock(product, wh);
        assertThat(s3.get("physicalQty").asInt()).isEqualTo(25);
        assertThat(s3.get("reservedQty").asInt()).isEqualTo(0);
        assertThat(s3.get("availableQty").asInt()).isEqualTo(25);
        assertThat(expect(api.get("/api/sales/orders/" + so1.id(), admin), 200).get("status").asText()).isEqualTo("DELIVERED");

        // ---------------------------------------------------------------- sales invoice + collection
        var sinv = expect(api.post("/api/sales/invoices/from-delivery/" + delivery.id(), admin, Map.of()), 201);
        assertThat(sinv.get("total").decimalValue()).isEqualByComparingTo("8850");              // 50 x 150 + 1350 GST
        expect(api.post("/api/sales/invoices/from-delivery/" + delivery.id(), admin, Map.of()), 400);
        assertThat(expect(api.get("/api/payments/customer-outstanding/" + customer, admin), 200).get("outstanding").decimalValue()).isEqualByComparingTo("8850");
        var pay = expect(api.post("/api/payments/customer", admin, Map.of("customerId", customer, "invoiceId", sinv.id(), "amount", 8850, "method", "UPI")), 201);
        assertThat(expect(api.get("/api/sales/invoices/" + sinv.id(), admin), 200).get("status").asText()).isEqualTo("PAID");
        assertThat(expect(api.get("/api/payments/customer-outstanding/" + customer, admin), 200).get("outstanding").decimalValue()).isEqualByComparingTo("0");
        assertThat(expect(api.get("/api/payments/customer/" + pay.id() + "/receipt", admin), 200).get("receiptNo").asText()).startsWith("RCT-");

        // ---------------------------------------------------------------- ledger tells the same story
        List<JsonNode> ledger = ledger(product);
        Set<String> types = ledger.stream().map(n -> n.get("type").asText()).collect(Collectors.toSet());
        assertThat(types).contains("PURCHASE_RECEIPT", "PURCHASE_DAMAGED", "RESERVATION", "SALES_DELIVERY");
        assertThat(ledger.stream().mapToInt(n -> n.get("physicalChange").asInt()).sum()).as("ledger sum == physical stock").isEqualTo(25);
        assertThat(ledger.stream().mapToInt(n -> n.get("reservedChange").asInt()).sum()).as("ledger sum == reserved stock").isEqualTo(0);

        // ---------------------------------------------------------------- reports & dashboard (deltas, other tests may add data)
        assertThat(report("/api/reports/gst", "netOutputTax").subtract(outBefore)).isEqualByComparingTo("1350");
        assertThat(report("/api/reports/gst", "netInputTax").subtract(inBefore)).isEqualByComparingTo("1350");
        assertThat(report("/api/reports/profit", "netRevenue").subtract(revBefore)).isEqualByComparingTo("7500");
        assertThat(report("/api/reports/profit", "costOfGoodsSold").subtract(cogsBefore)).isEqualByComparingTo("5000");
        var dash = expect(api.get("/api/dashboard", admin), 200);
        assertThat(dash.get("totalSalesAmount").decimalValue()).isGreaterThanOrEqualTo(new BigDecimal("8850"));
        assertThat(dash.get("monthly")).hasSize(12);
        expect(api.get("/api/reports/outstanding", admin), 200);
        expect(api.get("/api/reports/purchases", admin), 200);
        expect(api.get("/api/reports/sales", admin), 200);
    }

    @Test
    void salesOrderIsBlockedWhenCustomerCreditLimitWouldBeExceeded() {
        long wh = createWarehouse(), product = createProduct(10, 100, 0);
        addStock(product, wh, 50);
        long customer = expect(api.post("/api/master/customers", admin, Map.of("code", "CUS-" + uid(), "name", "Limited", "creditLimit", 500)), 201).id();
        var so = expect(api.post("/api/sales/orders", admin, Map.of("customerId", customer, "warehouseId", wh, "items", List.of(line(product, 6, 100, 0)))), 201);   // 600 > 500
        expect(api.post("/api/sales/orders/" + so.id() + "/submit", admin, null), 200);
        var denied = expect(api.post("/api/sales/orders/" + so.id() + "/approve", admin, null), 400);
        assertThat(denied.get("message").asText()).containsIgnoringCase("credit limit");
        assertThat(stock(product, wh).get("reservedQty").asInt()).isZero();
    }

    @Test
    void returnsMoveStockAndBalances() {
        long supplier = createSupplier(), customer = createCustomer(), wh = createWarehouse(), product = createProduct(100, 150, 0);
        addStock(product, wh, 10);
        // customer returns 2 pieces => stock +2 and customer is credited 300
        expect(api.post("/api/sales/returns", admin, Map.of("customerId", customer, "warehouseId", wh, "reason", "damaged on arrival",
                "items", List.of(Map.of("productId", product, "quantity", 2, "unitPrice", 150, "taxPercent", 0)))), 201);
        assertThat(stock(product, wh).get("physicalQty").asInt()).isEqualTo(12);
        assertThat(expect(api.get("/api/payments/customer-outstanding/" + customer, admin), 200).get("outstanding").decimalValue()).isEqualByComparingTo("-300");
        // returning more than we have to the supplier is refused
        expect(api.post("/api/purchase/returns", admin, Map.of("supplierId", supplier, "warehouseId", wh, "reason", "wrong item",
                "items", List.of(Map.of("productId", product, "quantity", 99, "unitPrice", 100, "taxPercent", 0)))), 400);
        expect(api.post("/api/purchase/returns", admin, Map.of("supplierId", supplier, "warehouseId", wh, "reason", "wrong item",
                "items", List.of(Map.of("productId", product, "quantity", 4, "unitPrice", 100, "taxPercent", 0)))), 201);
        assertThat(stock(product, wh).get("physicalQty").asInt()).isEqualTo(8);
        assertThat(expect(api.get("/api/payments/supplier-outstanding/" + supplier, admin), 200).get("outstanding").decimalValue()).isEqualByComparingTo("-400");
    }
}
