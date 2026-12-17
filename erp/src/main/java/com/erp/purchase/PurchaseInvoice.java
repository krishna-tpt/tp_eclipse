package com.erp.purchase;

import com.erp.common.PricedDoc;
import com.erp.common.PricedLine;
import com.erp.master.Supplier;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "purchase_invoices",
        uniqueConstraints = @UniqueConstraint(columnNames = {"supplier_id", "supplier_invoice_no"}),
        indexes = {@Index(columnList = "invoice_date"), @Index(columnList = "supplier_id")})
@Getter
@Setter
public class PurchaseInvoice extends PricedDoc {
    public enum Status { UNPAID, PARTIALLY_PAID, PAID }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Supplier supplier;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "purchase_order_id")
    private PurchaseOrder purchaseOrder;
    @ManyToOne(fetch = FetchType.LAZY)
    private GoodsReceipt grn;
    @Column(name = "supplier_invoice_no", nullable = false, length = 60)
    private String supplierInvoiceNo;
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

    @Entity(name = "PurchaseInvoiceItem")
    @Table(name = "purchase_invoice_items")
    @Getter
    @Setter
    public static class Item extends PricedLine {
        @ManyToOne(fetch = FetchType.LAZY, optional = false)
        private PurchaseInvoice invoice;
        private int quantity;
    }
}
