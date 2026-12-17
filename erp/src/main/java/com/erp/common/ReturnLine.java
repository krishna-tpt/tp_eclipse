package com.erp.common;

import com.erp.master.Product;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/** Embeddable line used by purchase returns and sales returns. */
@Embeddable
@Getter
@Setter
public class ReturnLine {
    @ManyToOne(fetch = FetchType.LAZY)
    private Product product;
    private int quantity;
    @Column(name = "unit_price", precision = 19, scale = 2)
    private BigDecimal unitPrice;
    @Column(name = "tax_percent", precision = 7, scale = 2)
    private BigDecimal taxPercent;
    @Column(name = "tax_amount", precision = 19, scale = 2)
    private BigDecimal taxAmount;
    @Column(precision = 19, scale = 2)
    private BigDecimal amount;
}
