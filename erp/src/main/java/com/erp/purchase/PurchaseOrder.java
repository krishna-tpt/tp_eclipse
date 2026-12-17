package com.erp.purchase;

import com.erp.common.PricedDoc;
import com.erp.common.PricedLine;
import com.erp.master.Supplier;
import com.erp.master.Warehouse;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "purchase_orders", indexes = {@Index(columnList = "supplier_id"), @Index(columnList = "status")})
@Getter
@Setter
public class PurchaseOrder extends PricedDoc {
    public enum Status { DRAFT, PENDING_APPROVAL, APPROVED, REJECTED, PARTIALLY_RECEIVED, RECEIVED, CLOSED, CANCELLED }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Supplier supplier;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Warehouse warehouse;
    @ManyToOne(fetch = FetchType.LAZY)
    private PurchaseRequisition requisition;
    @ManyToOne(fetch = FetchType.LAZY)
    private PurchaseQuotation quotation;
    @Column(name = "order_date")
    private LocalDate orderDate;
    @Column(name = "expected_date")
    private LocalDate expectedDate;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Status status = Status.DRAFT;
    @Column(length = 500)
    private String remarks;
    @Column(name = "approved_by")
    private String approvedBy;

    @OneToMany(mappedBy = "purchaseOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<Item> items = new ArrayList<>();

    @Entity(name = "PurchaseOrderItem")
    @Table(name = "purchase_order_items")
    @Getter
    @Setter
    public static class Item extends PricedLine {
        @ManyToOne(fetch = FetchType.LAZY, optional = false)
        @JoinColumn(name = "purchase_order_id")
        private PurchaseOrder purchaseOrder;
        @Column(name = "ordered_qty")
        private int orderedQty;
        @Column(name = "received_qty")
        private int receivedQty;
        @Column(name = "accepted_qty")
        private int acceptedQty;
        @Column(name = "damaged_qty")
        private int damagedQty;
        @Column(name = "rejected_qty")
        private int rejectedQty;

        public int getPendingQty() {
            return orderedQty - receivedQty;
        }
    }
}
