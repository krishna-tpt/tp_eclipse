package com.erp.reports;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reports")
public class ReportController {
	private final JdbcTemplate db;

	public ReportController(JdbcTemplate db) {
		this.db = db;
	}

	@GetMapping("/dashboard")
	public Map<String, Object> dashboard() {
		Map<String, Object> k = new LinkedHashMap<>();
		k.put("purchaseTotal",
				scalar("select coalesce(sum(total),0) from purchase_order where status not in ('REJECTED')"));
		k.put("salesTotal", scalar("select coalesce(sum(total),0) from sales_order where status not in ('REJECTED')"));
		k.put("inventoryValue", scalar(
				"select coalesce(sum(s.quantity*p.purchase_price),0) from inventory_stock s join product p on p.id=s.product_id"));
		k.put("customerCount", scalar("select count(*) from customer where active"));
		k.put("supplierCount", scalar("select count(*) from supplier where active"));
		k.put("productCount", scalar("select count(*) from product where active"));
		k.put("lowStockProducts", scalar(
				"select count(*) from product p left join (select product_id,sum(quantity-reserved) qty from inventory_stock group by product_id) s on s.product_id=p.id where p.active and coalesce(s.qty,0)<=p.minimum_stock and coalesce(s.qty,0)>0"));
		k.put("outOfStockProducts", scalar(
				"select count(*) from product p left join (select product_id,sum(quantity-reserved) qty from inventory_stock group by product_id) s on s.product_id=p.id where p.active and coalesce(s.qty,0)<=0"));
		k.put("pendingPurchaseOrders", scalar("select count(*) from purchase_order where status='PENDING_APPROVAL'"));
		k.put("pendingSalesOrders", scalar("select count(*) from sales_order where status='PENDING_APPROVAL'"));
		k.put("todaySales",
				scalar("select coalesce(sum(total),0) from sales_order where created_at::date=current_date"));
		k.put("monthlyTrend", db.queryForList(
				"select to_char(month,'YYYY-MM') month,purchases,sales from (select date_trunc('month',d)::date month from generate_series(current_date-interval '11 months',current_date,interval '1 month') d) m left join (select date_trunc('month',created_at)::date month,sum(total) purchases from purchase_order group by 1) p using(month) left join (select date_trunc('month',created_at)::date month,sum(total) sales from sales_order group by 1) s using(month) order by month"));
		k.put("recentStockMovements", db.queryForList(
				"select m.document_no,m.movement_type,m.quantity,m.created_at,p.sku,p.name,w.name warehouse from stock_movement m join product p on p.id=m.product_id join warehouse w on w.id=m.warehouse_id order by m.created_at desc limit 10"));
		return k;
	}

	@GetMapping("/stock")
	public List<Map<String, Object>> stock() {
		return db.queryForList(
				"select p.sku,p.name,w.code warehouse,s.quantity physical,s.reserved,s.quantity-s.reserved available,p.minimum_stock,(s.quantity*p.purchase_price) stock_value from inventory_stock s join product p on p.id=s.product_id join warehouse w on w.id=s.warehouse_id order by p.sku,w.code");
	}

	@GetMapping("/low-stock")
	public List<Map<String, Object>> lowStock() {
		return db.queryForList(
				"select p.id,p.sku,p.name,p.minimum_stock,coalesce(sum(s.quantity-s.reserved),0) available from product p left join inventory_stock s on s.product_id=p.id where p.active group by p.id having coalesce(sum(s.quantity-s.reserved),0)<=p.minimum_stock order by available");
	}

	@GetMapping("/sales")
	public List<Map<String, Object>> sales(@RequestParam(required = false) String from,
			@RequestParam(required = false) String to) {
		return dateReport("sales_order", from, to);
	}

	@GetMapping("/purchases")
	public List<Map<String, Object>> purchases(@RequestParam(required = false) String from,
			@RequestParam(required = false) String to) {
		return dateReport("purchase_order", from, to);
	}

	@GetMapping("/gst")
	public List<Map<String, Object>> gst() {
		return db.queryForList(
				"select 'SALES' doc_type,date_trunc('month',created_at)::date month,sum(subtotal) taxable,sum(tax_total) tax from sales_order group by 2 union all select 'PURCHASE',date_trunc('month',created_at)::date,sum(subtotal),sum(tax_total) from purchase_order group by 2 order by month desc");
	}

	@GetMapping("/outstanding")
	public Map<String, Object> outstanding() {
		return Map.of("supplierPayables", scalar(
				"select coalesce(sum(total),0) from purchase_order where status in ('APPROVED','PARTIALLY_RECEIVED','RECEIVED')"),
				"customerReceivables",
				scalar("select coalesce(sum(total),0) from sales_order where status in ('APPROVED','PARTIALLY_DELIVERED','DELIVERED')"));
	}

	@GetMapping("/profit")
	public List<Map<String, Object>> profit() {
		return db.queryForList(
				"select date_trunc('month',o.created_at)::date month,sum(i.delivered_qty*i.unit_price) sales_revenue,sum(i.delivered_qty*p.purchase_price) estimated_cost,sum(i.delivered_qty*(i.unit_price-p.purchase_price)) estimated_gross_profit from sales_order o join sales_order_item i on i.sales_order_id=o.id join product p on p.id=i.product_id group by 1 order by month desc");
	}

	private Object scalar(String sql) {
		return db.queryForObject(sql, Object.class);
	}

	private List<Map<String, Object>> dateReport(String table, String from, String to) {
		return db.queryForList(
				"select date(created_at) report_date,count(*) documents,sum(subtotal) subtotal,sum(tax_total) tax,sum(total) total from "
						+ table
						+ " where (? is null or created_at>=?::date) and (? is null or created_at < (?::date+interval '1 day')) group by date(created_at) order by report_date desc",
				from, from, to, to);
	}
}
