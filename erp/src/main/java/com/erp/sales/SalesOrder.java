package com.erp.sales;

import com.erp.common.PricedDoc;
import com.erp.common.PricedLine;
import com.erp.master.Customer;
import com.erp.master.Warehouse;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "sales_orders", indexes = {@Index(columnList = "customer_id"), @Index(columnList = "status")})
@Getter
@Setter
public class SalesOrder extends PricedDoc {
    public enum Status { DRAFT, PENDING_APPROVAL, APPROVED, REJECTED, PARTIALLY_DELIVERED, DELIVERED, CANCELLED, CLOSED }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Customer customer;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Warehouse warehouse;
    @ManyToOne(fetch = FetchType.LAZY)
    private SalesQuotation quotation;
    @Column(name = "order_date")
    private LocalDate orderDate;
    @Column(name = "expected_delivery_date")
    private LocalDate expectedDeliveryDate;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Status status = Status.DRAFT;
    @Column(length = 500)
    private String remarks;
    @Column(name = "approved_by")
    private String approvedBy;

    @OneToMany(mappedBy = "salesOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<Item> items = new ArrayList<>();

    @Entity(name = "SalesOrderItem")
    @Table(name = "sales_order_items")
    @Getter
    @Setter
    public static class Item extends PricedLine {
        @ManyToOne(fetch = FetchType.LAZY, optional = false)
        @JoinColumn(name = "sales_order_id")
        private SalesOrder salesOrder;
        @Column(name = "ordered_qty")
        private int orderedQty;
        /** currently reserved (not yet delivered) quantity */
        @Column(name = "reserved_qty")
        private int reservedQty;
        @Column(name = "delivered_qty")
        private int deliveredQty;

        public int getPendingQty() {
            return orderedQty - deliveredQty;
        }
    }
}
