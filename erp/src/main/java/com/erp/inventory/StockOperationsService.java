package com.erp.inventory;

import com.erp.audit.AuditService;
import com.erp.common.BusinessException;
import com.erp.common.DocumentNumberService;
import com.erp.common.NotFoundException;
import com.erp.inventory.InventoryDtos.*;
import com.erp.master.Product;
import com.erp.master.ProductRepository;
import com.erp.master.Warehouse;
import com.erp.master.WarehouseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/** Stock documents: adjustments, physical verification, warehouse transfers. */
@Service
@RequiredArgsConstructor
@Transactional
public class StockOperationsService {
    private final InventoryService inventory;
    private final StockAdjustmentRepository adjustments;
    private final StockTransferRepository transfers;
    private final ProductRepository products;
    private final WarehouseRepository warehouses;
    private final DocumentNumberService numbers;
    private final AuditService audit;

    private Product product(Long id) {
        Product p = products.findById(id).orElseThrow(() -> new NotFoundException("Product", id));
        if (!p.isActive()) throw new BusinessException("Product is inactive: " + p.getCode());
        return p;
    }

    private Warehouse warehouse(Long id) {
        Warehouse w = warehouses.findById(id).orElseThrow(() -> new NotFoundException("Warehouse", id));
        if (!w.isActive()) throw new BusinessException("Warehouse is inactive: " + w.getCode());
        return w;
    }

    public AdjustmentDto adjust(AdjustmentRequest r) {
        Warehouse w = warehouse(r.warehouseId());
        StockAdjustment a = new StockAdjustment();
        a.setDocNo(numbers.next("ADJ"));
        a.setWarehouse(w);
        a.setType(StockAdjustment.Type.MANUAL);
        a.setReason(r.reason());
        for (AdjustmentItemReq i : r.items()) {
            Product p = product(i.productId());
            int sys = inventory.lockedPhysicalQty(p.getId(), w.getId());
            inventory.adjust(p.getId(), w.getId(), i.quantityChange(), "STOCK_ADJUSTMENT", a.getDocNo(), r.reason());
            a.getItems().add(new StockAdjustment.Item(p, sys, null, i.quantityChange()));
        }
        adjustments.save(a);
        audit.log("STOCK_ADJUSTMENT", "StockAdjustment", a.getDocNo(), r.reason());
        return InventoryDtos.toDto(a);
    }

    /** Physical stock verification: counted qty vs system qty => adjustment is posted automatically. */
    public AdjustmentDto physicalCount(PhysicalCountRequest r) {
        Warehouse w = warehouse(r.warehouseId());
        StockAdjustment a = new StockAdjustment();
        a.setDocNo(numbers.next("PHY"));
        a.setWarehouse(w);
        a.setType(StockAdjustment.Type.PHYSICAL_COUNT);
        a.setReason(r.remarks() == null ? "Physical stock verification" : r.remarks());
        for (CountItemReq i : r.items()) {
            Product p = product(i.productId());
            int sys = inventory.lockedPhysicalQty(p.getId(), w.getId());
            int diff = i.countedQty() - sys;
            inventory.adjust(p.getId(), w.getId(), diff, "PHYSICAL_COUNT", a.getDocNo(), a.getReason());
            a.getItems().add(new StockAdjustment.Item(p, sys, i.countedQty(), diff));
        }
        adjustments.save(a);
        audit.log("PHYSICAL_COUNT", "StockAdjustment", a.getDocNo(), a.getReason());
        return InventoryDtos.toDto(a);
    }

    public TransferDto transfer(TransferRequest r) {
        if (r.fromWarehouseId().equals(r.toWarehouseId())) throw new BusinessException("Source and destination must differ");
        Warehouse from = warehouse(r.fromWarehouseId());
        Warehouse to = warehouse(r.toWarehouseId());
        StockTransfer t = new StockTransfer();
        t.setDocNo(numbers.next("TRF"));
        t.setFromWarehouse(from);
        t.setToWarehouse(to);
        t.setTransferDate(LocalDate.now());
        t.setRemarks(r.remarks());
        for (TransferItemReq i : r.items()) {
            Product p = product(i.productId());
            inventory.transfer(p.getId(), from.getId(), to.getId(), i.quantity(), t.getDocNo());
            t.getItems().add(new StockTransfer.Item(p, i.quantity()));
        }
        transfers.save(t);
        audit.log("STOCK_TRANSFER", "StockTransfer", t.getDocNo(), from.getCode() + " -> " + to.getCode());
        return InventoryDtos.toDto(t);
    }

    @Transactional(readOnly = true)
    public Page<AdjustmentDto> listAdjustments(Pageable p) {
        return adjustments.findAll(p).map(InventoryDtos::toDto);
    }

    @Transactional(readOnly = true)
    public Page<TransferDto> listTransfers(Pageable p) {
        return transfers.findAll(p).map(InventoryDtos::toDto);
    }
}
