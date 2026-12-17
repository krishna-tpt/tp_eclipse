package com.erp.inventory;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface StockBatchRepository extends JpaRepository<StockBatch, Long> {
    /** FEFO - first expiry first out. */
    @Query("select b from StockBatch b where b.product.id = :pid and b.warehouse.id = :wid and b.quantity > 0 "
            + "order by b.expiryDate asc nulls last, b.id asc")
    List<StockBatch> available(@Param("pid") Long productId, @Param("wid") Long warehouseId);

    Optional<StockBatch> findByProductIdAndWarehouseIdAndBatchNo(Long productId, Long warehouseId, String batchNo);

    @Query("select b from StockBatch b where b.quantity > 0 and b.expiryDate is not null and b.expiryDate <= :date "
            + "order by b.expiryDate asc")
    List<StockBatch> expiringOn(@Param("date") LocalDate date);

    @Query("select b from StockBatch b where b.product.id = :pid and b.quantity > 0 order by b.expiryDate asc nulls last")
    List<StockBatch> byProduct(@Param("pid") Long productId);
}
