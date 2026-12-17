package com.erp.purchase;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PurchaseInvoiceRepository extends JpaRepository<PurchaseInvoice, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from PurchaseInvoice i where i.id = :id")
    Optional<PurchaseInvoice> lockById(@Param("id") Long id);

    Page<PurchaseInvoice> findBySupplierId(Long supplierId, Pageable pageable);
    List<PurchaseInvoice> findBySupplierIdAndStatusInOrderByDueDateAsc(Long supplierId, Collection<PurchaseInvoice.Status> statuses);
    List<PurchaseInvoice> findByInvoiceDateBetweenOrderByInvoiceDateDesc(LocalDate from, LocalDate to);
    List<PurchaseInvoice> findByInvoiceDateGreaterThanEqual(LocalDate from);
    List<PurchaseInvoice> findTop10ByOrderByIdDesc();
    boolean existsByGrnId(Long grnId);

    @Query("select sum(i.total) from PurchaseInvoice i where i.supplier.id = :sid")
    BigDecimal sumTotalBySupplier(@Param("sid") Long supplierId);

    @Query("select sum(i.total) from PurchaseInvoice i")
    BigDecimal sumTotal();
}
