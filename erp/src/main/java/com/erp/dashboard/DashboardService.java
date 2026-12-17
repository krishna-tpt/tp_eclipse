package com.erp.dashboard;

import com.erp.common.Pricing;
import com.erp.inventory.StockQueryService;
import com.erp.master.CustomerRepository;
import com.erp.master.ProductRepository;
import com.erp.master.SupplierRepository;
import com.erp.purchase.PurchaseInvoice;
import com.erp.purchase.PurchaseInvoiceRepository;
import com.erp.purchase.PurchaseOrder;
import com.erp.purchase.PurchaseOrderRepository;
import com.erp.sales.SalesInvoice;
import com.erp.sales.SalesInvoiceRepository;
import com.erp.sales.SalesOrder;
import com.erp.sales.SalesOrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardService {
    private final PurchaseInvoiceRepository purchaseInvoices;
    private final SalesInvoiceRepository salesInvoices;
    private final PurchaseOrderRepository purchaseOrders;
    private final SalesOrderRepository salesOrders;
    private final CustomerRepository customers;
    private final SupplierRepository suppliers;
    private final ProductRepository products;
    private final StockQueryService stock;

    public record MonthlyPoint(String month, BigDecimal purchases, BigDecimal sales) {}
    public record RecentTxn(String type, String docNo, String party, BigDecimal amount, LocalDate date) {}
    public record DashboardDto(BigDecimal totalPurchaseAmount, BigDecimal totalSalesAmount, BigDecimal totalInventoryValue,
                               long totalCustomers, long totalSuppliers, long totalProducts, int lowStockProducts,
                               int outOfStockProducts, long pendingPurchaseOrders, long pendingSalesOrders,
                               BigDecimal todaysSales, List<MonthlyPoint> monthly, List<RecentTxn> recentTransactions) {}

    public DashboardDto summary() {
        LocalDate from = LocalDate.now().withDayOfMonth(1).minusMonths(11);
        Map<YearMonth, BigDecimal[]> months = new TreeMap<>();
        for (int i = 0; i < 12; i++) {
            months.put(YearMonth.from(from.plusMonths(i)), new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
        }
        for (PurchaseInvoice i : purchaseInvoices.findByInvoiceDateGreaterThanEqual(from)) {
            BigDecimal[] a = months.get(YearMonth.from(i.getInvoiceDate()));
            if (a != null) a[0] = a[0].add(i.getTotal());
        }
        for (SalesInvoice i : salesInvoices.findByInvoiceDateGreaterThanEqual(from)) {
            BigDecimal[] a = months.get(YearMonth.from(i.getInvoiceDate()));
            if (a != null) a[1] = a[1].add(i.getTotal());
        }
        List<MonthlyPoint> monthly = new ArrayList<>();
        months.forEach((k, v) -> monthly.add(new MonthlyPoint(k.toString(), Pricing.scale(v[0]), Pricing.scale(v[1]))));

        List<RecentTxn> recent = new ArrayList<>();
        for (PurchaseInvoice i : purchaseInvoices.findTop10ByOrderByIdDesc())
            recent.add(new RecentTxn("PURCHASE", i.getDocNo(), i.getSupplier().getName(), i.getTotal(), i.getInvoiceDate()));
        for (SalesInvoice i : salesInvoices.findTop10ByOrderByIdDesc())
            recent.add(new RecentTxn("SALE", i.getDocNo(), i.getCustomer().getName(), i.getTotal(), i.getInvoiceDate()));
        recent.sort(Comparator.comparing(RecentTxn::date, Comparator.nullsLast(Comparator.reverseOrder())));

        return new DashboardDto(
                Pricing.scale(purchaseInvoices.sumTotal()),
                Pricing.scale(salesInvoices.sumTotal()),
                stock.totalInventoryValue(),
                customers.countByActiveTrue(), suppliers.countByActiveTrue(), products.countByActiveTrue(),
                stock.lowStock().size(), stock.outOfStock().size(),
                purchaseOrders.countByStatusIn(EnumSet.of(PurchaseOrder.Status.PENDING_APPROVAL,
                        PurchaseOrder.Status.APPROVED, PurchaseOrder.Status.PARTIALLY_RECEIVED)),
                salesOrders.countByStatusIn(EnumSet.of(SalesOrder.Status.PENDING_APPROVAL,
                        SalesOrder.Status.APPROVED, SalesOrder.Status.PARTIALLY_DELIVERED)),
                Pricing.scale(salesInvoices.sumTotalOn(LocalDate.now())),
                monthly, recent.stream().limit(10).toList());
    }
}
