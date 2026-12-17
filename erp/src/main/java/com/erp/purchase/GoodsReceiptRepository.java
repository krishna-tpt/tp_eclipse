package com.erp.purchase;

import org.springframework.data.jpa.repository.JpaRepository;

public interface GoodsReceiptRepository extends JpaRepository<GoodsReceipt, Long> {
    boolean existsByPurchaseOrderIdAndReferenceNo(Long purchaseOrderId, String referenceNo);
}
