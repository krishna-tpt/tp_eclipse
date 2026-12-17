package com.erp.report;

import com.erp.common.Pricing;
import com.erp.inventory.InventoryDtos.StockRow;
import com.erp.inventory.MovementType;
import com.erp.inventory.StockMovementRepository;
import com.erp.inventory.StockQueryService;
import com.erp.master.Customer;
import com.erp.master.CustomerRepository;
import com.erp.master.Supplier;
import com.erp.master.SupplierRepository;
import com.erp.payment.PaymentDtos.OpenInvoiceDto;
import com.erp.payment.PaymentDtos.OutstandingDto;
import com.erp.payment.PaymentService;
import com.erp.purchase.PurchaseInvoice;
import com.erp.purchase.PurchaseInvoiceRepository;
import com.erp.purchase.PurchaseReturn;
import com.erp.purchase.PurchaseReturnRepository;
import com.erp.report.ReportDtos.*;
import com.erp.sales.SalesInvoice;
import com.erp.sales.SalesInvoiceRepository;
import com.erp.sales.SalesReturn;
import com.erp.sales.SalesReturnRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {
    private final PurchaseInvoiceRepository purchaseInvoices;
    private final SalesInvoiceRepository salesInvoices;
    private final PurchaseReturnRepository purchaseReturns;
    private final SalesReturnRepository salesReturns;
    private final StockMovementRepository movements;
    private final StockQueryService stock;
    private final SupplierRepository suppliers;
    private final CustomerRepository customers;
    private final PaymentService payments;

    // ---------------------------------------------------------------- purchase / sales
    public DocReport purchases(LocalDate from, LocalDate to) {
        List<DocRow> rows = purchaseInvoices.findByInvoiceDateBetweenOrderByInvoiceDateDesc(from, to).stream()
                .map(i -> new DocRow(i.getId(), i.getDocNo(), i.getInvoiceDate(), i.getSupplier().getName(), i.getSubtotal(),
                        i.getDiscountTotal(), i.getTaxTotal(), i.getTotal(), i.getPaidAmount(), i.getStatus().name())).toList();
        return summarize(from, to, rows);
    }

    public DocReport sales(LocalDate from, LocalDate to) {
        List<DocRow> rows = salesInvoices.findByInvoiceDateBetweenOrderByInvoiceDateDesc(from, to).stream()
                .map(i -> new DocRow(i.getId(), i.getDocNo(), i.getInvoiceDate(), i.getCustomer().getName(), i.getSubtotal(),
                        i.getDiscountTotal(), i.getTaxTotal(), i.getTotal(), i.getPaidAmount(), i.getStatus().name())).toList();
        return summarize(from, to, rows);
    }

    private static DocReport summarize(LocalDate from, LocalDate to, List<DocRow> rows) {
        BigDecimal total = BigDecimal.ZERO, tax = BigDecimal.ZERO, paid = BigDecimal.ZERO;
        for (DocRow r : rows) {
            total = total.add(r.total());
            tax = tax.add(r.tax());
            paid = paid.add(r.paid());
        }
        return new DocReport(from, to, rows, Pricing.scale(total), Pricing.scale(tax), Pricing.scale(paid));
    }

    // ---------------------------------------------------------------- stock
    public List<StockRow> stockReport(Long warehouseId) {
        return stock.allStock(warehouseId);
    }

    public List<WarehouseRow> warehouseReport() {
        Map<Long, WarehouseRow> map = new LinkedHashMap<>();
        for (StockRow r : stock.allStock(null)) {
            WarehouseRow old = map.get(r.warehouseId());
            map.put(r.warehouseId(), new WarehouseRow(r.warehouseId(), r.warehouseName(),
                    (old == null ? 0 : old.products()) + 1,
                    (old == null ? 0 : old.physicalQty()) + r.physicalQty(),
                    (old == null ? 0 : old.reservedQty()) + r.reservedQty(),
                    (old == null ? 0 : old.damagedQty()) + r.damagedQty(),
                    (old == null ? BigDecimal.ZERO : old.stockValue()).add(r.stockValue())));
        }
        return new ArrayList<>(map.values());
    }

    // ---------------------------------------------------------------- suppliers / customers
    public List<PartyRow> supplierReport() {
        List<PartyRow> out = new ArrayList<>();
        for (Supplier s : suppliers.findByActiveTrueOrderByName()) {
            OutstandingDto d = payments.supplierOutstanding(s.getId());
            out.add(new PartyRow(s.getId(), s.getName(), d.totalInvoiced(), d.totalPaid(), d.totalReturns(), d.outstanding()));
        }
        return out;
    }

    public List<PartyRow> customerReport() {
        List<PartyRow> out = new ArrayList<>();
        for (Customer c : customers.findByActiveTrueOrderByName()) {
            OutstandingDto d = payments.customerOutstanding(c.getId());
            out.add(new PartyRow(c.getId(), c.getName(), d.totalInvoiced(), d.totalPaid(), d.totalReturns(), d.outstanding()));
        }
        return out;
    }

    private static BigDecimal overdue(OutstandingDto d) {
        return d.openInvoices().stream().filter(i -> i.overdueDays() > 0).map(OpenInvoiceDto::balance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public OutstandingReport outstanding() {
        List<OutstandingRow> pay = new ArrayList<>();
        BigDecimal totalPay = BigDecimal.ZERO;
        for (Supplier s : suppliers.findByActiveTrueOrderByName()) {
            OutstandingDto d = payments.supplierOutstanding(s.getId());
            if (d.outstanding().signum() != 0) {
                pay.add(new OutstandingRow(s.getId(), s.getName(), d.outstanding(), overdue(d)));
                totalPay = totalPay.add(d.outstanding());
            }
        }
        List<OutstandingRow> rec = new ArrayList<>();
        BigDecimal totalRec = BigDecimal.ZERO;
        for (Customer c : customers.findByActiveTrueOrderByName()) {
            OutstandingDto d = payments.customerOutstanding(c.getId());
            if (d.outstanding().signum() != 0) {
                rec.add(new OutstandingRow(c.getId(), c.getName(), d.outstanding(), overdue(d)));
                totalRec = totalRec.add(d.outstanding());
            }
        }
        return new OutstandingReport(pay, Pricing.scale(totalPay), rec, Pricing.scale(totalRec));
    }

    // ---------------------------------------------------------------- GST
    public GstReport gst(LocalDate from, LocalDate to) {
        Map<BigDecimal, BigDecimal[]> out = new TreeMap<>();
        Map<BigDecimal, BigDecimal[]> in = new TreeMap<>();
        BigDecimal outTax = BigDecimal.ZERO, inTax = BigDecimal.ZERO;
        for (SalesInvoice i : salesInvoices.findByInvoiceDateBetweenOrderByInvoiceDateDesc(from, to)) {
            outTax = outTax.add(i.getTaxTotal());
            for (SalesInvoice.Item l : i.getItems()) addRate(out, l.getTaxPercent(), l.getGrossAmount().subtract(l.getDiscountAmount()), l.getTaxAmount());
        }
        for (PurchaseInvoice i : purchaseInvoices.findByInvoiceDateBetweenOrderByInvoiceDateDesc(from, to)) {
            inTax = inTax.add(i.getTaxTotal());
            for (PurchaseInvoice.Item l : i.getItems()) addRate(in, l.getTaxPercent(), l.getGrossAmount().subtract(l.getDiscountAmount()), l.getTaxAmount());
        }
        BigDecimal srTax = salesReturns.findByReturnDateBetween(from, to).stream().map(SalesReturn::getTaxTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal prTax = purchaseReturns.findByReturnDateBetween(from, to).stream().map(PurchaseReturn::getTaxTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal netOut = outTax.subtract(srTax);
        BigDecimal netIn = inTax.subtract(prTax);
        BigDecimal net = netOut.subtract(netIn);
        BigDecimal half = net.divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);   // intra-state assumption
        return new GstReport(from, to, rateRows(out), rateRows(in), Pricing.scale(outTax), Pricing.scale(srTax),
                Pricing.scale(inTax), Pricing.scale(prTax), Pricing.scale(netOut), Pricing.scale(netIn),
                Pricing.scale(net), half, net.subtract(half).setScale(2, RoundingMode.HALF_UP));
    }

    private static void addRate(Map<BigDecimal, BigDecimal[]> map, BigDecimal rate, BigDecimal taxable, BigDecimal tax) {
        BigDecimal[] a = map.computeIfAbsent(Pricing.nz(rate).stripTrailingZeros(), k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
        a[0] = a[0].add(taxable);
        a[1] = a[1].add(tax);
    }

    private static List<GstRateRow> rateRows(Map<BigDecimal, BigDecimal[]> map) {
        List<GstRateRow> rows = new ArrayList<>();
        map.forEach((rate, a) -> rows.add(new GstRateRow(rate, Pricing.scale(a[0]), Pricing.scale(a[1]))));
        return rows;
    }

    // ---------------------------------------------------------------- profit
    public ProfitReport profit(LocalDate from, LocalDate to) {
        BigDecimal revenue = salesInvoices.findByInvoiceDateBetweenOrderByInvoiceDateDesc(from, to).stream()
                .map(i -> i.getSubtotal().subtract(i.getDiscountTotal())).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal returned = salesReturns.findByReturnDateBetween(from, to).stream()
                .map(r -> r.getTotalAmount().subtract(r.getTaxTotal())).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal net = revenue.subtract(returned);
        BigDecimal delivered = Pricing.nz(movements.costOf(MovementType.SALES_DELIVERY, from.atStartOfDay(), to.plusDays(1).atStartOfDay()));
        BigDecimal restocked = Pricing.nz(movements.costOf(MovementType.SALES_RETURN, from.atStartOfDay(), to.plusDays(1).atStartOfDay()));
        BigDecimal cogs = delivered.add(restocked).negate();   // delivery cost is negative in the ledger
        BigDecimal profit = net.subtract(cogs);
        BigDecimal margin = net.signum() == 0 ? BigDecimal.ZERO
                : profit.multiply(Pricing.HUNDRED).divide(net, 2, RoundingMode.HALF_UP);
        return new ProfitReport(from, to, Pricing.scale(revenue), Pricing.scale(returned), Pricing.scale(net),
                Pricing.scale(cogs), Pricing.scale(profit), margin);
    }
}
