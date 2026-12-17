package com.erp.sales;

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

public interface SalesInvoiceRepository extends JpaRepository<SalesInvoice, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from SalesInvoice i where i.id = :id")
    Optional<SalesInvoice> lockById(@Param("id") Long id);

    Page<SalesInvoice> findByCustomerId(Long customerId, Pageable pageable);
    List<SalesInvoice> findByCustomerIdAndStatusInOrderByDueDateAsc(Long customerId, Collection<SalesInvoice.Status> statuses);
    List<SalesInvoice> findByInvoiceDateBetweenOrderByInvoiceDateDesc(LocalDate from, LocalDate to);
    List<SalesInvoice> findByInvoiceDateGreaterThanEqual(LocalDate from);
    List<SalesInvoice> findTop10ByOrderByIdDesc();
    boolean existsByDeliveryId(Long deliveryId);

    @Query("select sum(i.total) from SalesInvoice i where i.customer.id = :cid")
    BigDecimal sumTotalByCustomer(@Param("cid") Long customerId);

    @Query("select sum(i.total) from SalesInvoice i")
    BigDecimal sumTotal();

    @Query("select sum(i.total) from SalesInvoice i where i.invoiceDate = :d")
    BigDecimal sumTotalOn(@Param("d") LocalDate date);
}
