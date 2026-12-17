package com.erp.payment;

import com.erp.common.Doc;
import com.erp.common.PaymentMethod;
import com.erp.master.Supplier;
import com.erp.purchase.PurchaseInvoice;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/** purchaseInvoice == null  =>  advance payment. */
@Entity
@Table(name = "supplier_payments", indexes = @Index(columnList = "supplier_id"))
@Getter
@Setter
public class SupplierPayment extends Doc {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Supplier supplier;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "purchase_invoice_id")
    private PurchaseInvoice purchaseInvoice;
    @Column(precision = 19, scale = 2, nullable = false)
    private BigDecimal amount;
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private PaymentMethod method;
    @Column(name = "payment_date")
    private LocalDate paymentDate;
    @Column(name = "reference_no", length = 60)
    private String referenceNo;
    @Column(length = 500)
    private String remarks;
}
