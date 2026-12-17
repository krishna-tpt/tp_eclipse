package com.erp.inventory;

import com.erp.common.BusinessException;
import com.erp.master.Product;
import com.erp.master.ProductRepository;
import com.erp.master.WarehouseRepository;
import com.erp.notification.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * The ONLY place that changes stock. Every method:
 *  - must run inside the caller's DB transaction (Propagation.MANDATORY)
 *  - locks the (product, warehouse) stock row  (pessimistic lock) + @Version safety net
 *  - changes stock AND writes the ledger row in that same transaction
 *  - refuses to let physical / reserved / available go negative
 */
@Service
@RequiredArgsConstructor
public class InventoryService {
    private final InventoryStockRepository stocks;
    private final StockMovementRepository movements;
    private final StockBatchRepository batches;
    private final ProductRepository products;
    private final WarehouseRepository warehouses;
    private final NotificationService notifications;

    public record BatchPick(String batchNo, LocalDate expiry, int qty) {}

    // ---------------------------------------------------------------- locking
    @Transactional(propagation = Propagation.MANDATORY)
    public InventoryStock lock(Long productId, Long warehouseId) {
        return stocks.lockByProductAndWarehouse(productId, warehouseId).orElseGet(() -> {
            InventoryStock s = new InventoryStock();
            s.setProduct(products.getReferenceById(productId));
            s.setWarehouse(warehouses.getReferenceById(warehouseId));
            return stocks.saveAndFlush(s);
        });
    }

    private static void positive(int qty) {
        if (qty <= 0) throw new BusinessException("Quantity must be greater than zero");
    }

    private StockMovement post(InventoryStock s, MovementType type, int physical, int reserved, int damaged,
                               BigDecimal cost, String refType, String refNo, String batchNo, String remarks) {
        s.setPhysicalQty(s.getPhysicalQty() + physical);
        s.setReservedQty(s.getReservedQty() + reserved);
        s.setDamagedQty(s.getDamagedQty() + damaged);
        if (s.getPhysicalQty() < 0 || s.getReservedQty() < 0 || s.getDamagedQty() < 0
                || s.getReservedQty() > s.getPhysicalQty()) {
            throw new BusinessException("Insufficient stock for " + s.getProduct().getCode() + " in "
                    + s.getWarehouse().getCode() + " (on hand " + (s.getPhysicalQty() - physical)
                    + ", reserved " + (s.getReservedQty() - reserved) + ")");
        }
        stocks.save(s);

        StockMovement m = new StockMovement();
        m.setProduct(s.getProduct());
        m.setWarehouse(s.getWarehouse());
        m.setType(type);
        m.setPhysicalChange(physical);
        m.setReservedChange(reserved);
        m.setDamagedChange(damaged);
        m.setPhysicalAfter(s.getPhysicalQty());
        m.setReservedAfter(s.getReservedQty());
        m.setUnitCost(cost == null ? BigDecimal.ZERO : cost);
        m.setReferenceType(refType);
        m.setReferenceNo(refNo);
        m.setBatchNo(batchNo);
        m.setRemarks(remarks);
        movements.save(m);

        if (physical < 0 || reserved > 0) checkLowStock(s.getProduct());
        return m;
    }

    private void checkLowStock(Product p) {
        Long avail = stocks.totalAvailable(p.getId());
        long a = avail == null ? 0 : avail;
        if (a <= 0) {
            notifications.notifyOnce("OUT_OF_STOCK", "STOCK-OUT-" + p.getId(),
                    p.getCode() + " - " + p.getName() + " is OUT OF STOCK");
        } else if (a <= p.getMinStockLevel()) {
            notifications.notifyOnce("LOW_STOCK", "STOCK-LOW-" + p.getId(),
                    p.getCode() + " - " + p.getName() + " is low: available " + a + ", minimum " + p.getMinStockLevel());
        }
    }

    // ---------------------------------------------------------------- inward
    /** Accepted goods from GRN. Updates weighted average cost, batch and ledger. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void receive(Long productId, Long warehouseId, int qty, BigDecimal unitCost, String batchNo,
                        LocalDate expiry, String refType, String refNo) {
        positive(qty);
        InventoryStock s = lock(productId, warehouseId);
        BigDecimal cost = unitCost == null ? BigDecimal.ZERO : unitCost;
        int oldQty = s.getPhysicalQty();
        BigDecimal value = s.getAvgCost().multiply(BigDecimal.valueOf(oldQty)).add(cost.multiply(BigDecimal.valueOf(qty)));
        s.setAvgCost(value.divide(BigDecimal.valueOf((long) oldQty + qty), 4, RoundingMode.HALF_UP));
        post(s, MovementType.PURCHASE_RECEIPT, qty, 0, 0, cost, refType, refNo, batchNo, null);
        if (batchNo != null && !batchNo.isBlank()) addBatch(s, batchNo, expiry, qty);
    }

    /** Damaged goods received from supplier: tracked separately, NOT added to sellable stock. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void receiveDamaged(Long productId, Long warehouseId, int qty, String refType, String refNo) {
        positive(qty);
        InventoryStock s = lock(productId, warehouseId);
        post(s, MovementType.PURCHASE_DAMAGED, 0, 0, qty, s.getAvgCost(), refType, refNo, null, "Damaged on receipt");
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void customerReturn(Long productId, Long warehouseId, int qty, String refType, String refNo) {
        positive(qty);
        InventoryStock s = lock(productId, warehouseId);
        post(s, MovementType.SALES_RETURN, qty, 0, 0, s.getAvgCost(), refType, refNo, null, null);
    }

    // ---------------------------------------------------------------- reservation
    @Transactional(propagation = Propagation.MANDATORY)
    public void reserve(Long productId, Long warehouseId, int qty, String refType, String refNo) {
        positive(qty);
        InventoryStock s = lock(productId, warehouseId);
        if (s.getAvailableQty() < qty) {
            throw new BusinessException("Insufficient available stock for " + s.getProduct().getCode()
                    + ": available " + s.getAvailableQty() + ", requested " + qty);
        }
        post(s, MovementType.RESERVATION, 0, qty, 0, s.getAvgCost(), refType, refNo, null, null);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void releaseReservation(Long productId, Long warehouseId, int qty, String refType, String refNo) {
        positive(qty);
        InventoryStock s = lock(productId, warehouseId);
        post(s, MovementType.RESERVATION_RELEASE, 0, -qty, 0, s.getAvgCost(), refType, refNo, null, null);
    }

    // ---------------------------------------------------------------- outward
    /** Delivery of reserved goods: physical -qty AND reserved -qty. */
    @Transactional(propagation = Propagation.MANDATORY)
    public List<BatchPick> deliver(Long productId, Long warehouseId, int qty, String refType, String refNo) {
        positive(qty);
        InventoryStock s = lock(productId, warehouseId);
        post(s, MovementType.SALES_DELIVERY, -qty, -qty, 0, s.getAvgCost(), refType, refNo, null, null);
        return deductBatches(productId, warehouseId, qty);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void returnToSupplier(Long productId, Long warehouseId, int qty, String refType, String refNo) {
        positive(qty);
        InventoryStock s = lock(productId, warehouseId);
        if (s.getAvailableQty() < qty) {
            throw new BusinessException("Not enough available stock to return " + s.getProduct().getCode()
                    + ": available " + s.getAvailableQty() + ", requested " + qty);
        }
        post(s, MovementType.PURCHASE_RETURN, -qty, 0, 0, s.getAvgCost(), refType, refNo, null, null);
        deductBatches(productId, warehouseId, qty);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void adjust(Long productId, Long warehouseId, int change, String refType, String refNo, String reason) {
        if (change == 0) return;
        InventoryStock s = lock(productId, warehouseId);
        if (change < 0 && s.getAvailableQty() < -change) {
            throw new BusinessException("Cannot reduce " + s.getProduct().getCode() + " by " + (-change)
                    + ": available only " + s.getAvailableQty() + " (rest is reserved)");
        }
        post(s, MovementType.STOCK_ADJUSTMENT, change, 0, 0, s.getAvgCost(), refType, refNo, null, reason);
        if (change < 0) deductBatches(productId, warehouseId, -change);
    }

    /** Both sides update in one transaction. Locks are taken in id order => no deadlock. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void transfer(Long productId, Long fromWh, Long toWh, int qty, String refNo) {
        positive(qty);
        if (fromWh.equals(toWh)) throw new BusinessException("Source and destination warehouse must differ");
        InventoryStock src;
        InventoryStock dst;
        if (fromWh < toWh) {
            src = lock(productId, fromWh);
            dst = lock(productId, toWh);
        } else {
            dst = lock(productId, toWh);
            src = lock(productId, fromWh);
        }
        if (src.getAvailableQty() < qty) {
            throw new BusinessException("Insufficient available stock to transfer " + src.getProduct().getCode()
                    + ": available " + src.getAvailableQty() + ", requested " + qty);
        }
        BigDecimal cost = src.getAvgCost();
        post(src, MovementType.STOCK_TRANSFER_OUT, -qty, 0, 0, cost, "STOCK_TRANSFER", refNo, null, null);
        List<BatchPick> picks = deductBatches(productId, fromWh, qty);

        BigDecimal value = dst.getAvgCost().multiply(BigDecimal.valueOf(dst.getPhysicalQty()))
                .add(cost.multiply(BigDecimal.valueOf(qty)));
        dst.setAvgCost(value.divide(BigDecimal.valueOf((long) dst.getPhysicalQty() + qty), 4, RoundingMode.HALF_UP));
        post(dst, MovementType.STOCK_TRANSFER_IN, qty, 0, 0, cost, "STOCK_TRANSFER", refNo, null, null);
        for (BatchPick b : picks) addBatch(dst, b.batchNo(), b.expiry(), b.qty());
    }

    // ---------------------------------------------------------------- queries inside tx
    @Transactional(propagation = Propagation.MANDATORY)
    public int lockedPhysicalQty(Long productId, Long warehouseId) {
        return lock(productId, warehouseId).getPhysicalQty();
    }

    @Transactional(readOnly = true)
    public int availableQty(Long productId, Long warehouseId) {
        return stocks.findByProductIdAndWarehouseId(productId, warehouseId).map(InventoryStock::getAvailableQty).orElse(0);
    }

    // ---------------------------------------------------------------- batches (FEFO)
    private void addBatch(InventoryStock s, String batchNo, LocalDate expiry, int qty) {
        StockBatch b = batches.findByProductIdAndWarehouseIdAndBatchNo(s.getProduct().getId(), s.getWarehouse().getId(), batchNo)
                .orElseGet(() -> {
                    StockBatch nb = new StockBatch();
                    nb.setProduct(s.getProduct());
                    nb.setWarehouse(s.getWarehouse());
                    nb.setBatchNo(batchNo);
                    nb.setExpiryDate(expiry);
                    return nb;
                });
        b.setQuantity(b.getQuantity() + qty);
        batches.save(b);
    }

    private List<BatchPick> deductBatches(Long productId, Long warehouseId, int qty) {
        List<BatchPick> picks = new ArrayList<>();
        int remaining = qty;
        for (StockBatch b : batches.available(productId, warehouseId)) {
            if (remaining == 0) break;
            int take = Math.min(b.getQuantity(), remaining);
            b.setQuantity(b.getQuantity() - take);
            remaining -= take;
            picks.add(new BatchPick(b.getBatchNo(), b.getExpiryDate(), take));
        }
        return picks;
    }
}
