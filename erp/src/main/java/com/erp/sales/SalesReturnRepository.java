package com.erp.sales;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface SalesReturnRepository extends JpaRepository<SalesReturn, Long> {
    Page<SalesReturn> findByCustomerId(Long customerId, Pageable pageable);
    List<SalesReturn> findByReturnDateBetween(LocalDate from, LocalDate to);

    @Query("select sum(r.totalAmount) from SalesReturn r where r.customer.id = :cid")
    BigDecimal sumTotalByCustomer(@Param("cid") Long customerId);
}
