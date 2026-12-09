package com.erp.purchase;

import java.math.BigDecimal;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/purchases")
public class PurchaseController {
	private final JdbcTemplate db;

	public PurchaseController(JdbcTemplate db) {
		this.db = db;
	}

	@PostMapping("/orders")
	@Transactional
	@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','PURCHASE_MANAGER','PURCHASE_STAFF')")
	public Map<String, Object> create(@RequestBody CreateOrder in, Authentication auth) {
		if (in.items() == null || in.items().isEmpty())
			throw bad("At least one order item is required");
		String no = "PO-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
		Long id = db.queryForObject(
				"insert into purchase_order(order_no,supplier_id,warehouse_id,created_by) values(?,?,?,?) returning id",
				Long.class, no, in.supplierId(), in.warehouseId(), auth.getName());
		BigDecimal sub = BigDecimal.ZERO, tax = BigDecimal.ZERO;
		for (Item i : in.items()) {
			if (i.quantity() == null || i.quantity().signum() <= 0)
				throw bad("Quantity must be positive");
			var p = db.queryForMap("select purchase_price,tax_percent from product where id=? and active=true",
					i.productId());
			BigDecimal price = i.unitPrice() == null ? (BigDecimal) p.get("purchase_price") : i.unitPrice();
			BigDecimal rate = i.taxPercent() == null ? (BigDecimal) p.get("tax_percent") : i.taxPercent();
			db.update(
					"insert into purchase_order_item(purchase_order_id,product_id,quantity,unit_price,tax_percent) values(?,?,?,?,?)",
					id, i.productId(), i.quantity(), price, rate);
			BigDecimal line = i.quantity().multiply(price);
			sub = sub.add(line);
			tax = tax.add(line.multiply(rate).divide(new BigDecimal("100"), 2, java.math.RoundingMode.HALF_UP));
		}
		db.update("update purchase_order set subtotal=?,tax_total=?,total=? where id=?", sub, tax, sub.add(tax), id);
		return db.queryForMap("select * from purchase_order where id=?", id);
	}

	@PostMapping("/orders/{id}/approve")
	@Transactional
	@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','PURCHASE_MANAGER')")
	public Map<String, Object> approve(@PathVariable long id, @RequestBody(required = false) Decision d) {
		return decide(id, d, true);
	}

	@PostMapping("/orders/{id}/reject")
	@Transactional
	@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','PURCHASE_MANAGER')")
	public Map<String, Object> reject(@PathVariable long id, @RequestBody(required = false) Decision d) {
		return decide(id, d, false);
	}

	private Map<String, Object> decide(long id, Decision d, boolean ok) {
		String status = ok ? "APPROVED" : "REJECTED";
		int n = db.update("update purchase_order set status=? where id=? and status='PENDING_APPROVAL'", status, id);
		if (n == 0)
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Purchase order not found or already processed");
		return db.queryForMap("select * from purchase_order where id=?", id);
	}

	@PostMapping("/receipts")
	@Transactional
	@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','PURCHASE_MANAGER','PURCHASE_STAFF','INVENTORY_MANAGER')")
	public Map<String, Object> receive(@RequestBody Receipt in, Authentication auth) {
		var order = db.queryForList("select * from purchase_order where id=? for update", in.purchaseOrderId());
		if (order.isEmpty() || !"APPROVED".equals(order.get(0).get("status")))
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Only approved purchase orders can be received");
		long warehouse = ((Number) order.get(0).get("warehouse_id")).longValue();
		String grn = "GRN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
		Long rid = db.queryForObject(
				"insert into goods_receipt(grn_no,purchase_order_id,created_by) values(?,?,?) returning id", Long.class,
				grn, in.purchaseOrderId(), auth.getName());
		for (ReceiptItem ri : in.items()) {
			var it = db.queryForList(
					"select oi.*,p.id product_id from purchase_order_item oi join product p on p.id=oi.product_id where oi.id=? and oi.purchase_order_id=? for update",
					ri.orderItemId(), in.purchaseOrderId());
			if (it.isEmpty())
				throw bad("Invalid purchase order item");
			var row = it.get(0);
			BigDecimal q = ri.received(), accepted = ri.accepted() == null ? q : ri.accepted(),
					damaged = ri.damaged() == null ? BigDecimal.ZERO : ri.damaged(),
					rejected = ri.rejected() == null ? BigDecimal.ZERO : ri.rejected();
			if (q == null || q.signum() <= 0 || accepted.signum() < 0 || damaged.signum() < 0 || rejected.signum() < 0
					|| accepted.add(damaged).add(rejected).compareTo(q) != 0)
				throw bad("received quantity must equal accepted + damaged + rejected");
			BigDecimal outstanding = ((BigDecimal) row.get("quantity")).subtract((BigDecimal) row.get("received_qty"));
			if (q.compareTo(outstanding) > 0)
				throw new ResponseStatusException(HttpStatus.CONFLICT, "Receipt exceeds outstanding ordered quantity");
			db.update(
					"insert into goods_receipt_item(receipt_id,purchase_order_item_id,received_qty,accepted_qty,damaged_qty,rejected_qty) values(?,?,?,?,?,?)",
					rid, ri.orderItemId(), q, accepted, damaged, rejected);
			db.update("update purchase_order_item set received_qty=received_qty+? where id=?", q, ri.orderItemId());
			if (accepted.signum() > 0) {
				db.update(
						"insert into inventory_stock(product_id,warehouse_id,quantity) values(?,?,?) on conflict(product_id,warehouse_id) do update set quantity=inventory_stock.quantity+excluded.quantity,version=inventory_stock.version+1",
						row.get("product_id"), warehouse, accepted);
				db.update(
						"insert into stock_movement(document_no,product_id,warehouse_id,movement_type,quantity,unit_cost,reference_type,reference_id,created_by) values(?,?,?,?,?,?,?,?,?)",
						grn + "-" + ri.orderItemId(), row.get("product_id"), warehouse, "PURCHASE_RECEIPT", accepted,
						row.get("unit_price"), "GRN", rid, auth.getName());
			}
		}
		db.update(
				"update purchase_order set status=case when not exists(select 1 from purchase_order_item where purchase_order_id=? and received_qty<quantity) then 'RECEIVED' else 'PARTIALLY_RECEIVED' end where id=?",
				in.purchaseOrderId(), in.purchaseOrderId());
		return Map.of("grnNo", grn, "receiptId", rid, "status", "POSTED");
	}

	@GetMapping("/orders")
	public List<Map<String, Object>> orders() {
		return db.queryForList(
				"select o.*,s.name supplier,w.name warehouse from purchase_order o join supplier s on s.id=o.supplier_id join warehouse w on w.id=o.warehouse_id order by o.created_at desc limit 500");
	}

	@GetMapping("/report")
	public List<Map<String, Object>> report(@RequestParam(required = false) String from,
			@RequestParam(required = false) String to) {
		return db.queryForList(
				"select date(o.created_at) report_date,count(*) orders,sum(o.total) total,sum(o.tax_total) tax from purchase_order o where (? is null or o.created_at>=?::date) and (? is null or o.created_at < (?::date + interval '1 day')) group by date(o.created_at) order by report_date desc",
				from, from, to, to);
	}

	private ResponseStatusException bad(String x) {
		return new ResponseStatusException(HttpStatus.BAD_REQUEST, x);
	}

	public record Item(Long productId, BigDecimal quantity, BigDecimal unitPrice, BigDecimal taxPercent) {
	}

	public record CreateOrder(Long supplierId, Long warehouseId, List<Item> items) {
	}

	public record Decision(String reason) {
	}

	public record ReceiptItem(Long orderItemId, BigDecimal received, BigDecimal accepted, BigDecimal damaged,
			BigDecimal rejected) {
	}

	public record Receipt(Long purchaseOrderId, List<ReceiptItem> items) {
	}
}
