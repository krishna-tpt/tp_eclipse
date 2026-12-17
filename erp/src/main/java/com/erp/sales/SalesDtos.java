package com.erp.sales;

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
import java.util.List;

public final class SalesDtos {
    private SalesDtos() {}

    // ------------------------------------------------ requests
    public record SalesQuotationRequest(@NotNull Long customerId, LocalDate validUntil, String remarks,
                                        @NotEmpty List<@Valid LineRequest> items) {}
    public record SalesOrderRequest(@NotNull Long customerId, @NotNull Long warehouseId, LocalDate orderDate,
                                    LocalDate expectedDeliveryDate, String remarks,
                                    @NotEmpty List<@Valid LineRequest> items) {}
    public record RejectRequest(@NotBlank String reason) {}
    public record DeliveryItemReq(@NotNull Long soItemId, @Min(1) int quantity) {}
    public record DeliveryRequest(@NotNull Long salesOrderId, LocalDate deliveryDate, String remarks,
                                  @NotEmpty List<@Valid DeliveryItemReq> items) {}
    public record InvoiceFromDeliveryRequest(LocalDate invoiceDate, LocalDate dueDate) {}
    public record SalesReturnRequest(@NotNull Long customerId, @NotNull Long warehouseId, Long invoiceId,
                                     @NotBlank String reason, @NotEmpty List<@Valid ReturnLineRequest> items) {}

    // ------------------------------------------------ responses
    public record SalesQuotationDto(Long id, String docNo, Long customerId, String customerName, LocalDate validUntil,
                                    SalesQuotation.Status status, String remarks, BigDecimal subtotal,
                                    BigDecimal discountTotal, BigDecimal taxTotal, BigDecimal total, List<LineDto> items) {}

    public record SoLineDto(Long id, Long productId, String productCode, String productName, BigDecimal unitPrice,
                            BigDecimal discountPercent, BigDecimal taxPercent, BigDecimal lineTotal, int orderedQty,
                            int reservedQty, int deliveredQty, int pendingQty) {}
    public record SalesOrderDto(Long id, String docNo, Long customerId, String customerName, Long warehouseId,
                                String warehouseName, LocalDate orderDate, LocalDate expectedDeliveryDate,
                                SalesOrder.Status status, String remarks, String approvedBy, BigDecimal subtotal,
                                BigDecimal discountTotal, BigDecimal taxTotal, BigDecimal total, List<SoLineDto> items) {}

    public record DeliveryItemDto(Long soItemId, Long productId, String productCode, String productName, int quantity) {}
    public record DeliveryDto(Long id, String docNo, Long salesOrderId, String salesOrderNo, LocalDate deliveryDate,
                              boolean invoiced, String remarks, List<DeliveryItemDto> items) {}

    public record SalesInvoiceDto(Long id, String docNo, Long customerId, String customerName, Long salesOrderId,
                                  Long deliveryId, LocalDate invoiceDate, LocalDate dueDate, SalesInvoice.Status status,
                                  BigDecimal subtotal, BigDecimal discountTotal, BigDecimal taxTotal, BigDecimal total,
                                  BigDecimal paidAmount, BigDecimal balance, List<LineDto> items) {}

    public record SalesReturnDto(Long id, String docNo, Long customerId, String customerName, Long invoiceId,
                                 LocalDate returnDate, String reason, BigDecimal taxTotal, BigDecimal totalAmount,
                                 List<ReturnLineDto> items) {}

    public record AvailabilityDto(Long productId, Long warehouseId, int availableQty) {}

    // ------------------------------------------------ mapping
    public static SalesQuotationDto toDto(SalesQuotation q) {
        return new SalesQuotationDto(q.getId(), q.getDocNo(), q.getCustomer().getId(), q.getCustomer().getName(),
                q.getValidUntil(), q.getStatus(), q.getRemarks(), q.getSubtotal(), q.getDiscountTotal(), q.getTaxTotal(),
                q.getTotal(), q.getItems().stream().map(i -> LineDto.of(i, i.getQuantity())).toList());
    }

    public static SalesOrderDto toDto(SalesOrder o) {
        return new SalesOrderDto(o.getId(), o.getDocNo(), o.getCustomer().getId(), o.getCustomer().getName(),
                o.getWarehouse().getId(), o.getWarehouse().getName(), o.getOrderDate(), o.getExpectedDeliveryDate(),
                o.getStatus(), o.getRemarks(), o.getApprovedBy(), o.getSubtotal(), o.getDiscountTotal(), o.getTaxTotal(),
                o.getTotal(),
                o.getItems().stream().map(i -> new SoLineDto(i.getId(), i.getProduct().getId(), i.getProduct().getCode(),
                        i.getProduct().getName(), i.getUnitPrice(), i.getDiscountPercent(), i.getTaxPercent(),
                        i.getLineTotal(), i.getOrderedQty(), i.getReservedQty(), i.getDeliveredQty(),
                        i.getPendingQty())).toList());
    }

    public static DeliveryDto toDto(Delivery d) {
        return new DeliveryDto(d.getId(), d.getDocNo(), d.getSalesOrder().getId(), d.getSalesOrder().getDocNo(),
                d.getDeliveryDate(), d.isInvoiced(), d.getRemarks(),
                d.getItems().stream().map(i -> new DeliveryItemDto(i.getSoItemId(), i.getProduct().getId(),
                        i.getProduct().getCode(), i.getProduct().getName(), i.getQuantity())).toList());
    }

    public static SalesInvoiceDto toDto(SalesInvoice i) {
        return new SalesInvoiceDto(i.getId(), i.getDocNo(), i.getCustomer().getId(), i.getCustomer().getName(),
                i.getSalesOrder() == null ? null : i.getSalesOrder().getId(),
                i.getDelivery() == null ? null : i.getDelivery().getId(), i.getInvoiceDate(), i.getDueDate(),
                i.getStatus(), i.getSubtotal(), i.getDiscountTotal(), i.getTaxTotal(), i.getTotal(), i.getPaidAmount(),
                i.getBalance(), i.getItems().stream().map(l -> LineDto.of(l, l.getQuantity())).toList());
    }

    public static SalesReturnDto toDto(SalesReturn r) {
        return new SalesReturnDto(r.getId(), r.getDocNo(), r.getCustomer().getId(), r.getCustomer().getName(),
                r.getInvoice() == null ? null : r.getInvoice().getId(), r.getReturnDate(), r.getReason(),
                r.getTaxTotal(), r.getTotalAmount(), r.getItems().stream().map(ReturnLineDto::of).toList());
    }
}
