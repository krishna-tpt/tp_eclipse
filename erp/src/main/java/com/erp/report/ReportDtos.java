package com.erp.report;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class ReportDtos {
    private ReportDtos() {}

    public record DocRow(Long id, String docNo, LocalDate date, String party, BigDecimal subtotal, BigDecimal discount,
                         BigDecimal tax, BigDecimal total, BigDecimal paid, String status) {}
    public record DocReport(LocalDate from, LocalDate to, List<DocRow> rows, BigDecimal totalAmount, BigDecimal totalTax,
                            BigDecimal totalPaid) {}

    public record WarehouseRow(Long warehouseId, String warehouse, int products, long physicalQty, long reservedQty,
                               long damagedQty, BigDecimal stockValue) {}

    public record PartyRow(Long id, String name, BigDecimal invoiced, BigDecimal paid, BigDecimal returns,
                           BigDecimal outstanding) {}

    public record OutstandingRow(Long id, String name, BigDecimal outstanding, BigDecimal overdueAmount) {}
    public record OutstandingReport(List<OutstandingRow> suppliersPayable, BigDecimal totalPayable,
                                    List<OutstandingRow> customersReceivable, BigDecimal totalReceivable) {}

    public record GstRateRow(BigDecimal ratePercent, BigDecimal taxableValue, BigDecimal taxAmount) {}
    public record GstReport(LocalDate from, LocalDate to, List<GstRateRow> outputByRate, List<GstRateRow> inputByRate,
                            BigDecimal outputTax, BigDecimal salesReturnTax, BigDecimal inputTax,
                            BigDecimal purchaseReturnTax, BigDecimal netOutputTax, BigDecimal netInputTax,
                            BigDecimal netPayable, BigDecimal cgstPayable, BigDecimal sgstPayable) {}

    public record ProfitReport(LocalDate from, LocalDate to, BigDecimal salesRevenue, BigDecimal salesReturns,
                               BigDecimal netRevenue, BigDecimal costOfGoodsSold, BigDecimal grossProfit,
                               BigDecimal marginPercent) {}
}
