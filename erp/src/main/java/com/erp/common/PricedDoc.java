package com.erp.common;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.Collection;

@MappedSuperclass
@Getter
@Setter
public abstract class PricedDoc extends Doc {
    @Column(precision = 19, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO;
    @Column(name = "discount_total", precision = 19, scale = 2)
    private BigDecimal discountTotal = BigDecimal.ZERO;
    @Column(name = "tax_total", precision = 19, scale = 2)
    private BigDecimal taxTotal = BigDecimal.ZERO;
    @Column(precision = 19, scale = 2)
    private BigDecimal total = BigDecimal.ZERO;

    /** Totals are ALWAYS computed by the backend from the lines. */
    public void applyTotals(Collection<? extends PricedLine> lines) {
        BigDecimal sub = BigDecimal.ZERO, disc = BigDecimal.ZERO, tax = BigDecimal.ZERO, tot = BigDecimal.ZERO;
        for (PricedLine l : lines) {
            sub = sub.add(l.getGrossAmount());
            disc = disc.add(l.getDiscountAmount());
            tax = tax.add(l.getTaxAmount());
            tot = tot.add(l.getLineTotal());
        }
        this.subtotal = Pricing.scale(sub);
        this.discountTotal = Pricing.scale(disc);
        this.taxTotal = Pricing.scale(tax);
        this.total = Pricing.scale(tot);
    }
}
