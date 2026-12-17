package com.erp.purchase;

import com.erp.common.IdName;
import com.erp.common.LineDto;
import com.erp.common.LineRequest;
import com.erp.common.ReturnLineDto;
import com.erp.common.ReturnLineRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class PurchaseDtos {
    private PurchaseDtos() {}

    // ------------------------------------------------ requests
    public record ReqItemReq(@NotNull Long productId, @Min(1) int quantity, String remarks) {}
    public record RequisitionRequest(LocalDate requiredDate, String remarks, @NotEmpty List<@Valid ReqItemReq> items) {}
    public record RejectRequest(@NotBlank String reason) {}
    public record RfqRequest(@NotNull Long requisitionId, @NotEmpty List<Long> supplierIds, LocalDate dueDate) {}
    public record QuotationRequest(@NotNull Long rfqId, @NotNull Long supplierId, LocalDate validUntil,
                                   @NotEmpty List<@Valid LineRequest> items) {}
    public record PurchaseOrderRequest(@NotNull Long supplierId, @NotNull Long warehouseId, LocalDate orderDate,
                                       LocalDate expectedDate, String remarks, Long requisitionId,
                                       @NotEmpty List<@Valid LineRequest> items) {}
    public record GrnItemReq(@NotNull Long poItemId, @Min(0) int acceptedQty, @Min(0) int damagedQty,
                             @Min(0) int rejectedQty, String batchNo, LocalDate expiryDate) {}
    public record GrnRequest(@NotNull Long purchaseOrderId, @NotBlank String referenceNo, LocalDate receiptDate,
                             String remarks, @NotEmpty List<@Valid GrnItemReq> items) {}
    public record InvoiceFromGrnRequest(@NotBlank String supplierInvoiceNo, LocalDate invoiceDate, LocalDate dueDate) {}
    public record PurchaseReturnRequest(@NotNull Long supplierId, @NotNull Long warehouseId, Long invoiceId,
                                        @NotBlank String reason, @NotEmpty List<@Valid ReturnLineRequest> items) {}

    // ------------------------------------------------ responses
    public record ReqItemDto(Long productId, String productCode, String productName, int quantity, String remarks) {}
    public record RequisitionDto(Long id, String docNo, PurchaseRequisition.Status status, String requestedBy,
                                 LocalDate requiredDate, String remarks, String approvedBy, String rejectionReason,
                                 LocalDateTime createdAt, List<ReqItemDto> items) {}

    public record RfqDto(Long id, String docNo, Long requisitionId, String requisitionNo, Rfq.Status status,
                         LocalDate dueDate, List<IdName> suppliers) {}

    public record QuotationDto(Long id, String docNo, Long rfqId, Long supplierId, String supplierName,
                               LocalDate validUntil, PurchaseQuotation.Status status, BigDecimal subtotal,
                               BigDecimal discountTotal, BigDecimal taxTotal, BigDecimal total, List<LineDto> items) {}

    public record QuoteSummary(Long quotationId, String docNo, Long supplierId, String supplierName, BigDecimal total,
                               LocalDate validUntil, PurchaseQuotation.Status status) {}
    public record ProductBest(Long productId, String productCode, String productName, BigDecimal bestNetUnitPrice,
                              Long supplierId, String supplierName, Long quotationId) {}
    public record ComparisonDto(Long rfqId, List<QuoteSummary> quotations, Long lowestTotalQuotationId,
                                List<ProductBest> bestPerProduct) {}

    public record PoLineDto(Long id, Long productId, String productCode, String productName, BigDecimal unitPrice,
                            BigDecimal discountPercent, BigDecimal taxPercent, BigDecimal lineTotal,
                            int orderedQty, int receivedQty, int acceptedQty, int damagedQty, int rejectedQty,
                            int pendingQty) {}
    public record PurchaseOrderDto(Long id, String docNo, Long supplierId, String supplierName, Long warehouseId,
                                   String warehouseName, LocalDate orderDate, LocalDate expectedDate,
                                   PurchaseOrder.Status status, String remarks, String approvedBy, BigDecimal subtotal,
                                   BigDecimal discountTotal, BigDecimal taxTotal, BigDecimal total, List<PoLineDto> items) {}

    public record GrnItemDto(Long poItemId, Long productId, String productCode, String productName, int receivedQty,
                             int acceptedQty, int damagedQty, int rejectedQty, String batchNo, LocalDate expiryDate) {}
    public record GrnDto(Long id, String docNo, Long purchaseOrderId, String purchaseOrderNo, String referenceNo,
                         LocalDate receiptDate, Long warehouseId, boolean invoiced, String remarks, List<GrnItemDto> items) {}

    public record PurchaseInvoiceDto(Long id, String docNo, String supplierInvoiceNo, Long supplierId, String supplierName,
                                     Long purchaseOrderId, Long grnId, LocalDate invoiceDate, LocalDate dueDate,
                                     PurchaseInvoice.Status status, BigDecimal subtotal, BigDecimal discountTotal,
                                     BigDecimal taxTotal, BigDecimal total, BigDecimal paidAmount, BigDecimal balance,
                                     List<LineDto> items) {}

    public record PurchaseReturnDto(Long id, String docNo, Long supplierId, String supplierName, Long invoiceId,
                                    LocalDate returnDate, String reason, BigDecimal taxTotal, BigDecimal totalAmount,
                                    List<ReturnLineDto> items) {}

    // ------------------------------------------------ mapping
    public static RequisitionDto toDto(PurchaseRequisition r) {
        return new RequisitionDto(r.getId(), r.getDocNo(), r.getStatus(), r.getRequestedBy(), r.getRequiredDate(),
                r.getRemarks(), r.getApprovedBy(), r.getRejectionReason(), r.getCreatedAt(),
                r.getItems().stream().map(i -> new ReqItemDto(i.getProduct().getId(), i.getProduct().getCode(),
                        i.getProduct().getName(), i.getQuantity(), i.getRemarks())).toList());
    }

    public static RfqDto toDto(Rfq r) {
        return new RfqDto(r.getId(), r.getDocNo(), r.getRequisition().getId(), r.getRequisition().getDocNo(),
                r.getStatus(), r.getDueDate(),
                r.getSuppliers().stream().map(s -> new IdName(s.getId(), s.getName())).toList());
    }

    public static QuotationDto toDto(PurchaseQuotation q) {
        return new QuotationDto(q.getId(), q.getDocNo(), q.getRfq().getId(), q.getSupplier().getId(),
                q.getSupplier().getName(), q.getValidUntil(), q.getStatus(), q.getSubtotal(), q.getDiscountTotal(),
                q.getTaxTotal(), q.getTotal(), q.getItems().stream().map(i -> LineDto.of(i, i.getQuantity())).toList());
    }

    public static PurchaseOrderDto toDto(PurchaseOrder o) {
        return new PurchaseOrderDto(o.getId(), o.getDocNo(), o.getSupplier().getId(), o.getSupplier().getName(),
                o.getWarehouse().getId(), o.getWarehouse().getName(), o.getOrderDate(), o.getExpectedDate(),
                o.getStatus(), o.getRemarks(), o.getApprovedBy(), o.getSubtotal(), o.getDiscountTotal(),
                o.getTaxTotal(), o.getTotal(),
                o.getItems().stream().map(i -> new PoLineDto(i.getId(), i.getProduct().getId(), i.getProduct().getCode(),
                        i.getProduct().getName(), i.getUnitPrice(), i.getDiscountPercent(), i.getTaxPercent(),
                        i.getLineTotal(), i.getOrderedQty(), i.getReceivedQty(), i.getAcceptedQty(), i.getDamagedQty(),
                        i.getRejectedQty(), i.getPendingQty())).toList());
    }

    public static GrnDto toDto(GoodsReceipt g) {
        return new GrnDto(g.getId(), g.getDocNo(), g.getPurchaseOrder().getId(), g.getPurchaseOrder().getDocNo(),
                g.getReferenceNo(), g.getReceiptDate(), g.getWarehouse().getId(), g.isInvoiced(), g.getRemarks(),
                g.getItems().stream().map(i -> new GrnItemDto(i.getPoItemId(), i.getProduct().getId(),
                        i.getProduct().getCode(), i.getProduct().getName(), i.getReceivedQty(), i.getAcceptedQty(),
                        i.getDamagedQty(), i.getRejectedQty(), i.getBatchNo(), i.getExpiryDate())).toList());
    }

    public static PurchaseInvoiceDto toDto(PurchaseInvoice i) {
        return new PurchaseInvoiceDto(i.getId(), i.getDocNo(), i.getSupplierInvoiceNo(), i.getSupplier().getId(),
                i.getSupplier().getName(), i.getPurchaseOrder() == null ? null : i.getPurchaseOrder().getId(),
                i.getGrn() == null ? null : i.getGrn().getId(), i.getInvoiceDate(), i.getDueDate(), i.getStatus(),
                i.getSubtotal(), i.getDiscountTotal(), i.getTaxTotal(), i.getTotal(), i.getPaidAmount(), i.getBalance(),
                i.getItems().stream().map(l -> LineDto.of(l, l.getQuantity())).toList());
    }

    public static PurchaseReturnDto toDto(PurchaseReturn r) {
        return new PurchaseReturnDto(r.getId(), r.getDocNo(), r.getSupplier().getId(), r.getSupplier().getName(),
                r.getInvoice() == null ? null : r.getInvoice().getId(), r.getReturnDate(), r.getReason(),
                r.getTaxTotal(), r.getTotalAmount(), r.getItems().stream().map(ReturnLineDto::of).toList());
    }
}
