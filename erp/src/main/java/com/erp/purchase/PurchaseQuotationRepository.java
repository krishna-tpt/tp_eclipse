package com.erp.purchase;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PurchaseQuotationRepository extends JpaRepository<PurchaseQuotation, Long> {
    List<PurchaseQuotation> findByRfqId(Long rfqId);
    boolean existsByRfqIdAndSupplierId(Long rfqId, Long supplierId);
}
