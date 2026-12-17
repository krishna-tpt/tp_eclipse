package com.erp.sales;

import com.erp.common.Doc;
import com.erp.common.ReturnLine;
import com.erp.master.Customer;
import com.erp.master.Warehouse;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "sales_returns")
@Getter
@Setter
public class SalesReturn extends Doc {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Customer customer;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Warehouse warehouse;
    @ManyToOne(fetch = FetchType.LAZY)
    private SalesInvoice invoice;
    @Column(name = "return_date")
    private LocalDate returnDate;
    @Column(length = 500)
    private String reason;
    @Column(name = "tax_total", precision = 19, scale = 2)
    private BigDecimal taxTotal = BigDecimal.ZERO;
    @Column(name = "total_amount", precision = 19, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @ElementCollection
    @CollectionTable(name = "sales_return_items", joinColumns = @JoinColumn(name = "return_id"))
    private List<ReturnLine> items = new ArrayList<>();
}
