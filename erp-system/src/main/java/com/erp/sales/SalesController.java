package com.erp.sales;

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
@RequestMapping("/api/sales")
public class SalesController {
	private final JdbcTemplate db;

	public SalesController(JdbcTemplate db) {
		this.db = db;
	}

	@PostMapping("/orders")
	@Transactional
	@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','SALES_MANAGER','SALES_STAFF')")
	public Map<String, Object> create(@RequestBody CreateOrder in, Authentication auth) {
		if (in.items() == null || in.items().isEmpty())
			throw bad("At least one sales item required");
		String no = "SO-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
		Long id = db.queryForObject(
				"insert into sales_order(order_no,customer_id,warehouse_id,created_by) values(?,?,?,?) returning id",
				Long.class, no, in.customerId(), in.warehouseId(), auth.getName());
		BigDecimal sub = BigDecimal.ZERO, tax = BigDecimal.ZERO;
		for (Item i : in.items()) {
			if (i.quantity() == null || i.quantity().signum() <= 0)
				throw bad("Quantity must be positive");
			var p = db.queryForMap("select selling_price,tax_percent from product where id=? and active=true",
					i.productId());
			BigDecimal price = i.unitPrice() == null ? (BigDecimal) p.get("selling_price") : i.unitPrice();
			BigDecimal rate = i.taxPercent() == null ? (BigDecimal) p.get("tax_percent") : i.taxPercent();
			db.update(
					"insert into sales_order_item(sales_order_id,product_id,quantity,unit_price,tax_percent) values(?,?,?,?,?)",
					id, i.productId(), i.quantity(), price, rate);
			BigDecimal line = i.quantity().multiply(price);
			sub = sub.add(line);
			tax = tax.add(line.multiply(rate).divide(new BigDecimal("100"), 2, java.math.RoundingMode.HALF_UP));
		}
		db.update("update sales_order set subtotal=?,tax_total=?,total=? where id=?", sub, tax, sub.add(tax), id);
		return db.queryForMap("select * from sales_order where id=?", id);
	}

	@PostMapping("/orders/{id}/approve")
	@Transactional
	@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','SALES_MANAGER')")
	public Map<String, Object> approve(@PathVariable long id) {
		var order = db.queryForList("select * from sales_order where id=? for update", id);
		if (order.isEmpty() || !"PENDING_APPROVAL".equals(order.get(0).get("status")))
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Sales order not found or already processed");
		long wh = ((Number) order.get(0).get("warehouse_id")).longValue();
		var items = db.queryForList("select * from sales_order_item where sales_order_id=?", id);
		for (var i : items) {
			long p = ((Number) i.get("product_id")).longValue();
			BigDecimal qty = (BigDecimal) i.get("quantity");
			db.update(
					"insert into inventory_stock(product_id,warehouse_id,quantity) values(?,?,0) on conflict(product_id,warehouse_id) do nothing",
					p, wh);
			var stock = db.queryForMap(
					"select quantity,reserved from inventory_stock where product_id=? and warehouse_id=? for update", p,
					wh);
			if (((BigDecimal) stock.get("quantity")).subtract((BigDecimal) stock.get("reserved")).compareTo(qty) < 0)
				throw new ResponseStatusException(HttpStatus.CONFLICT,
						"Insufficient available stock for product id " + p);
			db.update(
					"update inventory_stock set reserved=reserved+?,version=version+1 where product_id=? and warehouse_id=?",
					qty, p, wh);
		}
		db.update("update sales_order set status='APPROVED' where id=?", id);
		return db.queryForMap("select * from sales_order where id=?", id);
	}

	@PostMapping("/orders/{id}/deliveries")
	@Transactional
	@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','SALES_MANAGER','SALES_STAFF','INVENTORY_MANAGER')")
	public Map<String, Object> deliver(@PathVariable long id, @RequestBody Delivery in, Authentication auth) {
		var ord = db.queryForList("select * from sales_order where id=? for update", id);
		if (ord.isEmpty() || !Set.of("APPROVED", "PARTIALLY_DELIVERED").contains(ord.get(0).get("status")))
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Order is not ready for delivery");
		long wh = ((Number) ord.get(0).get("warehouse_id")).longValue();
		String doc = "DLV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
		for (DeliveryItem di : in.items()) {
			var rows = db.queryForList("select * from sales_order_item where id=? and sales_order_id=? for update",
					di.orderItemId(), id);
			if (rows.isEmpty() || di.quantity() == null || di.quantity().signum() <= 0)
				throw bad("Invalid delivery item/quantity");
			var row = rows.get(0);
			BigDecimal remain = ((BigDecimal) row.get("quantity")).subtract((BigDecimal) row.get("delivered_qty"));
			if (di.quantity().compareTo(remain) > 0)
				throw new ResponseStatusException(HttpStatus.CONFLICT, "Delivery exceeds undelivered quantity");
			long p = ((Number) row.get("product_id")).longValue();
			var s = db.queryForMap(
					"select quantity,reserved from inventory_stock where product_id=? and warehouse_id=? for update", p,
					wh);
			if (((BigDecimal) s.get("quantity")).compareTo(di.quantity()) < 0
					|| ((BigDecimal) s.get("reserved")).compareTo(di.quantity()) < 0)
				throw new ResponseStatusException(HttpStatus.CONFLICT, "Reserved stock no longer available");
			db.update(
					"update inventory_stock set quantity=quantity-?,reserved=reserved-?,version=version+1 where product_id=? and warehouse_id=?",
					di.quantity(), di.quantity(), p, wh);
			db.update("update sales_order_item set delivered_qty=delivered_qty+? where id=?", di.quantity(),
					di.orderItemId());
			db.update(
					"insert into stock_movement(document_no,product_id,warehouse_id,movement_type,quantity,unit_cost,reference_type,reference_id,created_by) values(?,?,?,?,?,?,?,?,?)",
					doc + "-" + di.orderItemId(), p, wh, "SALES_DELIVERY", di.quantity(), row.get("unit_price"),
					"SALES_ORDER", id, auth.getName());
		}
		String newStatus = db.queryForObject(
				"select case when not exists(select 1 from sales_order_item where sales_order_id=? and delivered_qty<quantity) then 'DELIVERED' else 'PARTIALLY_DELIVERED' end",
				String.class, id);
		db.update("update sales_order set status=? where id=?", newStatus, id);
		return Map.of("deliveryNo", doc, "salesOrderId", id, "status", newStatus);
	}

	@GetMapping("/orders")
	public List<Map<String, Object>> orders() {
		return db.queryForList(
				"select o.*,c.name customer,w.name warehouse from sales_order o join customer c on c.id=o.customer_id join warehouse w on w.id=o.warehouse_id order by o.created_at desc limit 500");
	}

	private ResponseStatusException bad(String s) {
		return new ResponseStatusException(HttpStatus.BAD_REQUEST, s);
	}

	public record Item(Long productId, BigDecimal quantity, BigDecimal unitPrice, BigDecimal taxPercent) {
	}

	public record CreateOrder(Long customerId, Long warehouseId, List<Item> items) {
	}

	public record DeliveryItem(Long orderItemId, BigDecimal quantity) {
	}

	public record Delivery(List<DeliveryItem> items) {
	}
}
