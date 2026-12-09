package com.erp.inventory;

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
@RequestMapping("/api/inventory")
public class InventoryController {
	private final JdbcTemplate db;

	public InventoryController(JdbcTemplate db) {
		this.db = db;
	}

	@GetMapping("/stock")
	public List<Map<String, Object>> stock() {
		return db.queryForList(
				"select s.product_id,p.sku,p.name,s.warehouse_id,w.code warehouse,s.quantity physical,s.reserved,s.quantity-s.reserved available,p.minimum_stock from inventory_stock s join product p on p.id=s.product_id join warehouse w on w.id=s.warehouse_id order by p.sku,w.code");
	}

	@GetMapping("/ledger")
	public List<Map<String, Object>> ledger(@RequestParam(required = false) Long productId,
			@RequestParam(required = false) Long warehouseId) {
		return db.queryForList(
				"select m.*,p.sku,p.name,w.code warehouse from stock_movement m join product p on p.id=m.product_id join warehouse w on w.id=m.warehouse_id where (? is null or m.product_id=?) and (? is null or m.warehouse_id=?) order by m.created_at desc limit 500",
				productId, productId, warehouseId, warehouseId);
	}

	@PostMapping("/movements")
	@Transactional
	@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','INVENTORY_MANAGER')")
	public Map<String, Object> movement(@RequestBody Move in, Authentication auth) {
		if (in.quantity() == null || in.quantity().signum() == 0)
			throw bad("quantity must be non-zero");
		String kind = Optional.ofNullable(in.type()).orElse("").toUpperCase(Locale.ROOT);
		if (!Set.of("STOCK_IN", "STOCK_OUT", "ADJUSTMENT").contains(kind)
				|| (!kind.equals("ADJUSTMENT") && in.quantity().signum() < 0))
			throw bad("type must be STOCK_IN, STOCK_OUT or ADJUSTMENT; only adjustments may be negative");
		long product = in.productId(), warehouse = in.warehouseId();
		lock(product, warehouse);
		BigDecimal before = balance(product, warehouse);
		BigDecimal delta = kind.equals("STOCK_OUT") ? in.quantity().negate() : in.quantity();
		BigDecimal after = before.add(delta);
		if (after.signum() < 0)
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Insufficient physical stock");
		if (after.compareTo(reserved(product, warehouse)) < 0)
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Adjustment would consume reserved stock");
		String doc = required(in.documentNo(), "documentNo");
		db.update("update inventory_stock set quantity=?,version=version+1 where product_id=? and warehouse_id=?",
				after, product, warehouse);
		String movementType = kind.equals("ADJUSTMENT") ? (delta.signum() < 0 ? "ADJUSTMENT_OUT" : "ADJUSTMENT_IN")
				: kind;
		try {
			db.update(
					"insert into stock_movement(document_no,product_id,warehouse_id,movement_type,quantity,unit_cost,reference_type,note,created_by) values(?,?,?,?,?,?,?,?,?)",
					doc, product, warehouse, movementType, in.quantity().abs(),
					in.unitCost() == null ? BigDecimal.ZERO : in.unitCost(), in.referenceType(), in.note(),
					auth.getName());
		} catch (Exception e) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Duplicate movement document number");
		}
		return Map.of("documentNo", doc, "before", before, "delta", delta, "after", after, "available",
				after.subtract(reserved(product, warehouse)));
	}

	@PostMapping("/transfers")
	@Transactional
	@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','INVENTORY_MANAGER')")
	public Map<String, Object> transfer(@RequestBody Transfer in, Authentication auth) {
		if (in.fromWarehouseId() == in.toWarehouseId())
			throw bad("Source and destination warehouses must differ");
		if (in.quantity() == null || in.quantity().signum() <= 0)
			throw bad("quantity must be positive");
		long a = Math.min(in.fromWarehouseId(), in.toWarehouseId()),
				b = Math.max(in.fromWarehouseId(), in.toWarehouseId());
		lock(in.productId(), a);
		lock(in.productId(), b);
		BigDecimal src = balance(in.productId(), in.fromWarehouseId());
		if (src.subtract(reserved(in.productId(), in.fromWarehouseId())).compareTo(in.quantity()) < 0)
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Insufficient available stock");
		String doc = required(in.documentNo(), "documentNo");
		db.update(
				"update inventory_stock set quantity=quantity-?,version=version+1 where product_id=? and warehouse_id=?",
				in.quantity(), in.productId(), in.fromWarehouseId());
		db.update(
				"insert into inventory_stock(product_id,warehouse_id,quantity) values(?,?,?) on conflict(product_id,warehouse_id) do update set quantity=inventory_stock.quantity+excluded.quantity,version=inventory_stock.version+1",
				in.productId(), in.toWarehouseId(), in.quantity());
		db.update(
				"insert into stock_movement(document_no,product_id,warehouse_id,movement_type,quantity,reference_type,note,created_by) values(?,?,?,?,?,?,?,?)",
				doc + "-OUT", in.productId(), in.fromWarehouseId(), "STOCK_TRANSFER_OUT", in.quantity(), "TRANSFER",
				in.note(), auth.getName());
		db.update(
				"insert into stock_movement(document_no,product_id,warehouse_id,movement_type,quantity,reference_type,note,created_by) values(?,?,?,?,?,?,?,?)",
				doc + "-IN", in.productId(), in.toWarehouseId(), "STOCK_TRANSFER_IN", in.quantity(), "TRANSFER",
				in.note(), auth.getName());
		return Map.of("documentNo", doc, "quantity", in.quantity(), "status", "COMPLETED");
	}

	private void lock(long p, long w) {
		db.update(
				"insert into inventory_stock(product_id,warehouse_id,quantity) values(?,?,0) on conflict(product_id,warehouse_id) do nothing",
				p, w);
		db.queryForObject("select id from inventory_stock where product_id=? and warehouse_id=? for update", Long.class,
				p, w);
	}

	private BigDecimal balance(long p, long w) {
		return db.queryForObject("select quantity from inventory_stock where product_id=? and warehouse_id=?",
				BigDecimal.class, p, w);
	}

	private BigDecimal reserved(long p, long w) {
		return db.queryForObject("select reserved from inventory_stock where product_id=? and warehouse_id=?",
				BigDecimal.class, p, w);
	}

	private String required(String v, String n) {
		if (v == null || v.isBlank())
			throw bad(n + " is required");
		return v.trim();
	}

	private ResponseStatusException bad(String s) {
		return new ResponseStatusException(HttpStatus.BAD_REQUEST, s);
	}

	public record Move(Long productId, Long warehouseId, BigDecimal quantity, BigDecimal unitCost, String type,
			String documentNo, String referenceType, String note) {
	}

	public record Transfer(Long productId, Long fromWarehouseId, Long toWarehouseId, BigDecimal quantity,
			String documentNo, String note) {
	}
}
