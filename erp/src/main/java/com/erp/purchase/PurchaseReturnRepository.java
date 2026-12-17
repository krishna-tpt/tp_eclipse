package com.erp.purchase;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface PurchaseReturnRepository extends JpaRepository<PurchaseReturn, Long> {
    Page<PurchaseReturn> findBySupplierId(Long supplierId, Pageable pageable);
    List<PurchaseReturn> findByReturnDateBetween(LocalDate from, LocalDate to);

    @Query("select sum(r.totalAmount) from PurchaseReturn r where r.supplier.id = :sid")
    BigDecimal sumTotalBySupplier(@Param("sid") Long supplierId);
}
