package com.erp.purchase;

import com.erp.common.Doc;
import com.erp.master.Product;
import com.erp.master.Warehouse;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** GRN. (purchase order + supplier delivery reference) is unique => duplicate GRN posting is impossible. */
@Entity
@Table(name = "goods_receipts",
        uniqueConstraints = @UniqueConstraint(columnNames = {"purchase_order_id", "reference_no"}))
@Getter
@Setter
public class GoodsReceipt extends Doc {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "purchase_order_id")
    private PurchaseOrder purchaseOrder;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Warehouse warehouse;
    @Column(name = "reference_no", nullable = false, length = 60)
    private String referenceNo;
    @Column(name = "receipt_date")
    private LocalDate receiptDate;
    @Column(length = 500)
    private String remarks;
    private boolean invoiced;

    @ElementCollection
    @CollectionTable(name = "goods_receipt_items", joinColumns = @JoinColumn(name = "receipt_id"))
    private List<Item> items = new ArrayList<>();

    @Embeddable
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Item {
        @Column(name = "po_item_id")
        private Long poItemId;
        @ManyToOne(fetch = FetchType.LAZY)
        private Product product;
        @Column(name = "received_qty")
        private int receivedQty;
        @Column(name = "accepted_qty")
        private int acceptedQty;
        @Column(name = "damaged_qty")
        private int damagedQty;
        @Column(name = "rejected_qty")
        private int rejectedQty;
        @Column(name = "batch_no", length = 60)
        private String batchNo;
        @Column(name = "expiry_date")
        private LocalDate expiryDate;
    }
}
