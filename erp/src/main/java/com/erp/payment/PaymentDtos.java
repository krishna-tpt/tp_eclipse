package com.erp.payment;

import com.erp.common.PaymentMethod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class PaymentDtos {
    private PaymentDtos() {}

    public record SupplierPaymentRequest(@NotNull Long supplierId, Long invoiceId,
                                         @NotNull @DecimalMin(value = "0.01") BigDecimal amount,
                                         @NotNull PaymentMethod method, LocalDate paymentDate, String referenceNo,
                                         String remarks) {}
    public record CustomerPaymentRequest(@NotNull Long customerId, Long invoiceId,
                                         @NotNull @DecimalMin(value = "0.01") BigDecimal amount,
                                         @NotNull PaymentMethod method, LocalDate paymentDate, String referenceNo,
                                         String remarks) {}

    public record PaymentDto(Long id, String docNo, Long partyId, String partyName, Long invoiceId, String invoiceNo,
                             boolean advance, BigDecimal amount, PaymentMethod method, LocalDate paymentDate,
                             String referenceNo, String remarks) {}

    public record OpenInvoiceDto(Long invoiceId, String docNo, LocalDate invoiceDate, LocalDate dueDate,
                                 BigDecimal total, BigDecimal paid, BigDecimal balance, long overdueDays) {}

    /** outstanding = opening + invoiced - paid - returns. Negative value means advance / credit balance. */
    public record OutstandingDto(Long partyId, String partyName, BigDecimal openingBalance, BigDecimal totalInvoiced,
                                 BigDecimal totalPaid, BigDecimal totalReturns, BigDecimal outstanding,
                                 List<OpenInvoiceDto> openInvoices) {}

    public record ReceiptDto(String receiptNo, LocalDate date, String companyName, String companyGst, String companyAddress,
                             String customerName, String customerGst, String invoiceNo, BigDecimal amount,
                             PaymentMethod method, String referenceNo, BigDecimal customerOutstandingAfter) {}
}
