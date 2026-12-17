package com.erp.payment;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface SupplierPaymentRepository extends JpaRepository<SupplierPayment, Long> {
    Page<SupplierPayment> findBySupplierId(Long supplierId, Pageable pageable);
    List<SupplierPayment> findByPaymentDateBetween(LocalDate from, LocalDate to);

    @Query("select sum(p.amount) from SupplierPayment p where p.supplier.id = :sid")
    BigDecimal sumBySupplier(@Param("sid") Long supplierId);
}
