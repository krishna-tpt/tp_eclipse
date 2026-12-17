package com.erp.payment;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface CustomerPaymentRepository extends JpaRepository<CustomerPayment, Long> {
    Page<CustomerPayment> findByCustomerId(Long customerId, Pageable pageable);
    List<CustomerPayment> findByPaymentDateBetween(LocalDate from, LocalDate to);

    @Query("select sum(p.amount) from CustomerPayment p where p.customer.id = :cid")
    BigDecimal sumByCustomer(@Param("cid") Long customerId);
}
