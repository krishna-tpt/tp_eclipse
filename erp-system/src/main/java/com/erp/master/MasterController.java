package com.erp.master;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.access.prepost.PreAuthorize;

@RestController
@RequestMapping("/api/masters")
public class MasterController {
	private final JdbcTemplate jdbc;
	private final NamedParameterJdbcTemplate named;
	private static final Map<String, Set<String>> FIELDS = Map.of("products",
			Set.of("sku", "name", "category_id", "brand", "unit_id", "barcode", "description", "purchase_price",
					"selling_price", "tax_percent", "minimum_stock", "active"),
			"categories", Set.of("code", "name", "description", "active"), "suppliers",
			Set.of("code", "name", "contact_person", "phone", "email", "gst_number", "address", "payment_terms",
					"opening_balance", "active"),
			"customers",
			Set.of("code", "name", "phone", "email", "gst_number", "billing_address", "shipping_address",
					"credit_limit", "payment_terms", "opening_balance", "active"),
			"units", Set.of("code", "name"), "warehouses", Set.of("code", "name", "address", "active"));

	public MasterController(JdbcTemplate jdbc, NamedParameterJdbcTemplate named) {
		this.jdbc = jdbc;
		this.named = named;
	}

	@GetMapping("/{type}")
	public List<Map<String, Object>> list(@PathVariable String type,
			@RequestParam(defaultValue = "false") boolean inactive) {
		String table = table(type);
		boolean hasActive = !type.equals("units");
		return jdbc.queryForList("select * from " + table + (inactive || !hasActive ? "" : " where active=true")
				+ " order by id desc limit 500");
	}

	@GetMapping("/{type}/{id}")
	public Map<String, Object> one(@PathVariable String type, @PathVariable long id) {
		try {
			return jdbc.queryForMap("select * from " + table(type) + " where id=?", id);
		} catch (Exception e) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Record not found");
		}
	}

	@PostMapping("/{type}")
	@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','PURCHASE_MANAGER','PURCHASE_STAFF','INVENTORY_MANAGER','SALES_MANAGER','SALES_STAFF')")
	public Map<String, Object> create(@PathVariable String type, @RequestBody Map<String, Object> body) {
		return save(type, body, null);
	}

	@PutMapping("/{type}/{id}")
	@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','PURCHASE_MANAGER','PURCHASE_STAFF','INVENTORY_MANAGER','SALES_MANAGER','SALES_STAFF')")
	public Map<String, Object> update(@PathVariable String type, @PathVariable long id,
			@RequestBody Map<String, Object> body) {
		return save(type, body, id);
	}

	@DeleteMapping("/{type}/{id}")
	@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
	public Map<String, Object> deactivate(@PathVariable String type, @PathVariable long id) {
		String t = table(type);
		if (type.equals("units"))
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Units cannot be deactivated; remove references before a future archival operation");
		int n = jdbc.update("update " + t + " set active=false where id=?", id);
		if (n == 0)
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Record not found");
		return Map.of("id", id, "active", false);
	}

	private String table(String type) {
		if (!FIELDS.containsKey(type))
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown master type");
		return switch (type) {
		case "products" -> "product";
		case "categories" -> "category";
		case "suppliers" -> "supplier";
		case "customers" -> "customer";
		case "units" -> "unit";
		default -> "warehouse";
		};
	}

	private Map<String, Object> save(String type, Map<String, Object> body, Long id) {
		String t = table(type);
		if (body.isEmpty())
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body is empty");
		for (String k : body.keySet())
			if (!FIELDS.get(type).contains(k))
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported field: " + k);
		Map<String, Object> values = new LinkedHashMap<>(body);
		if (type.equals("products"))
			values.put("updated_at", java.time.OffsetDateTime.now());
		String cols = String.join(",", values.keySet());
		String binds = String.join(",", values.keySet().stream().map(k -> ":" + k).toList());
		String sql;
		if (id == null)
			sql = "insert into " + t + " (" + cols + ") values (" + binds + ") returning *";
		else {
			String set = String.join(",", values.keySet().stream().map(k -> k + "= :" + k).toList());
			sql = "update " + t + " set " + set + " where id=:__id returning *";
			values.put("__id", id);
		}
		try {
			return named.queryForMap(sql, values);
		} catch (org.springframework.dao.EmptyResultDataAccessException e) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Record not found");
		} catch (org.springframework.dao.DataIntegrityViolationException e) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Duplicate code/SKU or invalid relationship");
		}
	}
}
