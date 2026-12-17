package com.erp.report;

import com.erp.inventory.InventoryDtos.AlertRow;
import com.erp.inventory.InventoryDtos.StockRow;
import com.erp.inventory.StockQueryService;
import com.erp.report.ReportDtos.*;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/** All reports are read-only: every authenticated role (incl. VIEWER) can see them. Dates default to current month. */
@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {
    private final ReportService reports;
    private final StockQueryService stock;

    private static LocalDate fromOrDefault(LocalDate d) {
        return d != null ? d : LocalDate.now().withDayOfMonth(1);
    }

    private static LocalDate toOrDefault(LocalDate d) {
        return d != null ? d : LocalDate.now();
    }

    @GetMapping("/purchases")
    public DocReport purchases(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reports.purchases(fromOrDefault(from), toOrDefault(to));
    }

    @GetMapping("/sales")
    public DocReport sales(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reports.sales(fromOrDefault(from), toOrDefault(to));
    }

    @GetMapping("/stock")
    public List<StockRow> stock(@RequestParam(required = false) Long warehouseId) {
        return reports.stockReport(warehouseId);
    }

    @GetMapping("/low-stock")
    public List<AlertRow> lowStock() {
        return stock.lowStock();
    }

    @GetMapping("/warehouses")
    public List<WarehouseRow> warehouses() {
        return reports.warehouseReport();
    }

    @GetMapping("/suppliers")
    public List<PartyRow> suppliers() {
        return reports.supplierReport();
    }

    @GetMapping("/customers")
    public List<PartyRow> customers() {
        return reports.customerReport();
    }

    @GetMapping("/outstanding")
    public OutstandingReport outstanding() {
        return reports.outstanding();
    }

    @GetMapping("/gst")
    public GstReport gst(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reports.gst(fromOrDefault(from), toOrDefault(to));
    }

    @GetMapping("/profit")
    public ProfitReport profit(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reports.profit(fromOrDefault(from), toOrDefault(to));
    }
}
