package com.erp.payment;

import com.erp.common.Doc;
import com.erp.common.PaymentMethod;
import com.erp.master.Customer;
import com.erp.sales.SalesInvoice;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/** salesInvoice == null  =>  advance collection. docNo is the receipt number. */
@Entity
@Table(name = "customer_payments", indexes = @Index(columnList = "customer_id"))
@Getter
@Setter
public class CustomerPayment extends Doc {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Customer customer;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sales_invoice_id")
    private SalesInvoice salesInvoice;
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
