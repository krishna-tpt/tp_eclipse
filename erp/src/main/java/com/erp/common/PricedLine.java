package com.erp.common;

import com.erp.master.Product;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@MappedSuperclass
@Getter
@Setter
public abstract class PricedLine extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Product product;

    @Column(name = "unit_price", precision = 19, scale = 2)
    private BigDecimal unitPrice = BigDecimal.ZERO;
    @Column(name = "discount_percent", precision = 7, scale = 2)
    private BigDecimal discountPercent = BigDecimal.ZERO;
    @Column(name = "tax_percent", precision = 7, scale = 2)
    private BigDecimal taxPercent = BigDecimal.ZERO;
    @Column(name = "gross_amount", precision = 19, scale = 2)
    private BigDecimal grossAmount = BigDecimal.ZERO;
    @Column(name = "discount_amount", precision = 19, scale = 2)
    private BigDecimal discountAmount = BigDecimal.ZERO;
    @Column(name = "tax_amount", precision = 19, scale = 2)
    private BigDecimal taxAmount = BigDecimal.ZERO;
    @Column(name = "line_total", precision = 19, scale = 2)
    private BigDecimal lineTotal = BigDecimal.ZERO;

    public void recalc(int qty) {
        Pricing.Line l = Pricing.calc(qty, unitPrice, discountPercent, taxPercent);
        this.grossAmount = l.gross();
        this.discountAmount = l.discount();
        this.taxAmount = l.tax();
        this.lineTotal = l.total();
    }
}
