package com.erp.inventory;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long>, JpaSpecificationExecutor<StockMovement> {
    /** sum(physicalChange * unitCost) for one movement type in a period (negative for outward movements). */
    @Query("select sum(m.physicalChange * m.unitCost) from StockMovement m "
            + "where m.type = :type and m.createdAt >= :from and m.createdAt < :to")
    BigDecimal costOf(@Param("type") MovementType type, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
