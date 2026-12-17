package com.erp.inventory;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface InventoryStockRepository extends JpaRepository<InventoryStock, Long>, JpaSpecificationExecutor<InventoryStock> {

    /** Row lock: two users selling the same stock are serialised here. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from InventoryStock s where s.product.id = :pid and s.warehouse.id = :wid")
    Optional<InventoryStock> lockByProductAndWarehouse(@Param("pid") Long productId, @Param("wid") Long warehouseId);

    Optional<InventoryStock> findByProductIdAndWarehouseId(Long productId, Long warehouseId);

    @Query("select sum(s.physicalQty - s.reservedQty) from InventoryStock s where s.product.id = :pid")
    Long totalAvailable(@Param("pid") Long productId);

    @Query("select sum(s.avgCost * s.physicalQty) from InventoryStock s")
    BigDecimal totalValue();

    @Query("select s.product.id, sum(s.physicalQty), sum(s.reservedQty) from InventoryStock s group by s.product.id")
    List<Object[]> totalsByProduct();
}
