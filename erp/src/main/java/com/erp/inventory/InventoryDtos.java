package com.erp.inventory;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class InventoryDtos {
    private InventoryDtos() {}

    public record StockRow(Long productId, String productCode, String productName, Long warehouseId, String warehouseName,
                           int physicalQty, int reservedQty, int availableQty, int damagedQty,
                           BigDecimal avgCost, BigDecimal stockValue) {}

    public record LedgerRow(Long id, LocalDateTime date, String productCode, String productName, String warehouse,
                            MovementType type, int physicalChange, int reservedChange, int damagedChange,
                            int physicalAfter, int reservedAfter, BigDecimal unitCost, String referenceType,
                            String referenceNo, String batchNo, String remarks, String createdBy) {}

    public record AlertRow(Long productId, String productCode, String productName, long physicalQty, long reservedQty,
                           long availableQty, int minStockLevel, int reorderLevel) {}

    public record ValuationRow(Long productId, String productCode, String productName, long quantity,
                               BigDecimal avgCost, BigDecimal value) {}

    public record Valuation(List<ValuationRow> rows, BigDecimal totalValue) {}

    public record BatchRow(Long productId, String productCode, String productName, String warehouse,
                           String batchNo, LocalDate expiryDate, int quantity) {}

    // ---- requests
    public record AdjustmentItemReq(@NotNull Long productId, int quantityChange) {}
    public record AdjustmentRequest(@NotNull Long warehouseId, @NotBlank String reason,
                                    @NotEmpty List<@Valid AdjustmentItemReq> items) {}

    public record CountItemReq(@NotNull Long productId, @Min(0) int countedQty) {}
    public record PhysicalCountRequest(@NotNull Long warehouseId, String remarks,
                                       @NotEmpty List<@Valid CountItemReq> items) {}

    public record TransferItemReq(@NotNull Long productId, @Min(1) int quantity) {}
    public record TransferRequest(@NotNull Long fromWarehouseId, @NotNull Long toWarehouseId, String remarks,
                                  @NotEmpty List<@Valid TransferItemReq> items) {}

    // ---- documents
    public record AdjustmentItemDto(Long productId, String productCode, String productName, int systemQty,
                                    Integer countedQty, int quantityChange) {}
    public record AdjustmentDto(Long id, String docNo, Long warehouseId, String warehouseName, StockAdjustment.Type type,
                                String reason, LocalDateTime createdAt, String createdBy, List<AdjustmentItemDto> items) {}

    public record TransferItemDto(Long productId, String productCode, String productName, int quantity) {}
    public record TransferDto(Long id, String docNo, Long fromWarehouseId, String fromWarehouse, Long toWarehouseId,
                              String toWarehouse, LocalDate transferDate, String remarks, List<TransferItemDto> items) {}

    public static AdjustmentDto toDto(StockAdjustment a) {
        return new AdjustmentDto(a.getId(), a.getDocNo(), a.getWarehouse().getId(), a.getWarehouse().getName(), a.getType(),
                a.getReason(), a.getCreatedAt(), a.getCreatedBy(),
                a.getItems().stream().map(i -> new AdjustmentItemDto(i.getProduct().getId(), i.getProduct().getCode(),
                        i.getProduct().getName(), i.getSystemQty(), i.getCountedQty(), i.getQuantityChange())).toList());
    }

    public static TransferDto toDto(StockTransfer t) {
        return new TransferDto(t.getId(), t.getDocNo(), t.getFromWarehouse().getId(), t.getFromWarehouse().getName(),
                t.getToWarehouse().getId(), t.getToWarehouse().getName(), t.getTransferDate(), t.getRemarks(),
                t.getItems().stream().map(i -> new TransferItemDto(i.getProduct().getId(), i.getProduct().getCode(),
                        i.getProduct().getName(), i.getQuantity())).toList());
    }
}
