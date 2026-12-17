package com.erp.purchase;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PurchaseRequisitionRepository extends JpaRepository<PurchaseRequisition, Long> {
    Page<PurchaseRequisition> findByStatus(PurchaseRequisition.Status status, Pageable pageable);
}
