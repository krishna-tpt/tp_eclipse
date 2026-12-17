package com.erp.sales;

import com.erp.common.PricedDoc;
import com.erp.common.PricedLine;
import com.erp.master.Customer;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "sales_invoices", indexes = {@Index(columnList = "invoice_date"), @Index(columnList = "customer_id")})
@Getter
@Setter
public class SalesInvoice extends PricedDoc {
    public enum Status { UNPAID, PARTIALLY_PAID, PAID }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Customer customer;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sales_order_id")
    private SalesOrder salesOrder;
    @ManyToOne(fetch = FetchType.LAZY)
    private Delivery delivery;
    @Column(name = "invoice_date")
    private LocalDate invoiceDate;
    @Column(name = "due_date")
    private LocalDate dueDate;
    @Column(name = "paid_amount", precision = 19, scale = 2)
    private BigDecimal paidAmount = BigDecimal.ZERO;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.UNPAID;

    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<Item> items = new ArrayList<>();

    public BigDecimal getBalance() {
        return getTotal().subtract(paidAmount);
    }

    @Entity(name = "SalesInvoiceItem")
    @Table(name = "sales_invoice_items")
    @Getter
    @Setter
    public static class Item extends PricedLine {
        @ManyToOne(fetch = FetchType.LAZY, optional = false)
        private SalesInvoice invoice;
        private int quantity;
    }
}
