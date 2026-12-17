package com.erp.inventory;

import com.erp.inventory.InventoryDtos.*;
import com.erp.master.Product;
import com.erp.master.ProductRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StockQueryService {
    private final InventoryStockRepository stocks;
    private final StockMovementRepository movements;
    private final StockBatchRepository batches;
    private final ProductRepository products;

    public StockRow toRow(InventoryStock s) {
        BigDecimal value = s.getAvgCost().multiply(BigDecimal.valueOf(s.getPhysicalQty())).setScale(2, RoundingMode.HALF_UP);
        return new StockRow(s.getProduct().getId(), s.getProduct().getCode(), s.getProduct().getName(),
                s.getWarehouse().getId(), s.getWarehouse().getName(), s.getPhysicalQty(), s.getReservedQty(),
                s.getAvailableQty(), s.getDamagedQty(), s.getAvgCost(), value);
    }

    public Page<StockRow> stock(Long productId, Long warehouseId, Pageable pageable) {
        Specification<InventoryStock> spec = (root, q, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (productId != null) ps.add(cb.equal(root.get("product").get("id"), productId));
            if (warehouseId != null) ps.add(cb.equal(root.get("warehouse").get("id"), warehouseId));
            return cb.and(ps.toArray(new Predicate[0]));
        };
        return stocks.findAll(spec, pageable).map(this::toRow);
    }

    public List<StockRow> allStock(Long warehouseId) {
        List<InventoryStock> all = stocks.findAll();
        return all.stream()
                .filter(s -> warehouseId == null || s.getWarehouse().getId().equals(warehouseId))
                .map(this::toRow).toList();
    }

    public Page<LedgerRow> ledger(Long productId, Long warehouseId, LocalDate from, LocalDate to, MovementType type,
                                  Pageable pageable) {
        Specification<StockMovement> spec = (root, q, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (productId != null) ps.add(cb.equal(root.get("product").get("id"), productId));
            if (warehouseId != null) ps.add(cb.equal(root.get("warehouse").get("id"), warehouseId));
            if (type != null) ps.add(cb.equal(root.get("type"), type));
            if (from != null) ps.add(cb.greaterThanOrEqualTo(root.<LocalDateTime>get("createdAt"), from.atStartOfDay()));
            if (to != null) ps.add(cb.lessThan(root.<LocalDateTime>get("createdAt"), to.plusDays(1).atStartOfDay()));
            return cb.and(ps.toArray(new Predicate[0]));
        };
        return movements.findAll(spec, pageable).map(m -> new LedgerRow(m.getId(), m.getCreatedAt(),
                m.getProduct().getCode(), m.getProduct().getName(), m.getWarehouse().getName(), m.getType(),
                m.getPhysicalChange(), m.getReservedChange(), m.getDamagedChange(), m.getPhysicalAfter(),
                m.getReservedAfter(), m.getUnitCost(), m.getReferenceType(), m.getReferenceNo(), m.getBatchNo(),
                m.getRemarks(), m.getCreatedBy()));
    }

    private Map<Long, long[]> totals() {
        Map<Long, long[]> map = new HashMap<>();
        for (Object[] r : stocks.totalsByProduct()) {
            map.put((Long) r[0], new long[]{((Number) r[1]).longValue(), ((Number) r[2]).longValue()});
        }
        return map;
    }

    private AlertRow alertRow(Product p, long[] t) {
        long phys = t == null ? 0 : t[0];
        long res = t == null ? 0 : t[1];
        return new AlertRow(p.getId(), p.getCode(), p.getName(), phys, res, phys - res, p.getMinStockLevel(), p.getReorderLevel());
    }

    /** available > 0 but <= minimum stock level */
    public List<AlertRow> lowStock() {
        Map<Long, long[]> t = totals();
        List<AlertRow> out = new ArrayList<>();
        for (Product p : products.findByActiveTrue()) {
            AlertRow r = alertRow(p, t.get(p.getId()));
            if (r.availableQty() > 0 && r.availableQty() <= p.getMinStockLevel()) out.add(r);
        }
        return out;
    }

    /** available <= 0 */
    public List<AlertRow> outOfStock() {
        Map<Long, long[]> t = totals();
        List<AlertRow> out = new ArrayList<>();
        for (Product p : products.findByActiveTrue()) {
            AlertRow r = alertRow(p, t.get(p.getId()));
            if (r.availableQty() <= 0) out.add(r);
        }
        return out;
    }

    public Valuation valuation() {
        Map<Long, ValuationRow> map = new LinkedHashMap<>();
        for (InventoryStock s : stocks.findAll()) {
            if (s.getPhysicalQty() == 0) continue;
            BigDecimal v = s.getAvgCost().multiply(BigDecimal.valueOf(s.getPhysicalQty()));
            ValuationRow old = map.get(s.getProduct().getId());
            long qty = s.getPhysicalQty() + (old == null ? 0 : old.quantity());
            BigDecimal val = v.add(old == null ? BigDecimal.ZERO : old.value());
            map.put(s.getProduct().getId(), new ValuationRow(s.getProduct().getId(), s.getProduct().getCode(),
                    s.getProduct().getName(), qty, val.divide(BigDecimal.valueOf(qty), 4, RoundingMode.HALF_UP),
                    val.setScale(2, RoundingMode.HALF_UP)));
        }
        BigDecimal total = map.values().stream().map(ValuationRow::value).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Valuation(new ArrayList<>(map.values()), total);
    }

    public List<BatchRow> batchesFor(Long productId) {
        return batches.byProduct(productId).stream().map(this::batchRow).toList();
    }

    public List<BatchRow> expiringWithin(int days) {
        return batches.expiringOn(LocalDate.now().plusDays(days)).stream().map(this::batchRow).toList();
    }

    private BatchRow batchRow(StockBatch b) {
        return new BatchRow(b.getProduct().getId(), b.getProduct().getCode(), b.getProduct().getName(),
                b.getWarehouse().getName(), b.getBatchNo(), b.getExpiryDate(), b.getQuantity());
    }

    public BigDecimal totalInventoryValue() {
        BigDecimal v = stocks.totalValue();
        return v == null ? BigDecimal.ZERO : v.setScale(2, RoundingMode.HALF_UP);
    }
}
