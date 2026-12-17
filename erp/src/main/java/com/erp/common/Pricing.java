package com.erp.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Pricing {
    private Pricing() {}

    public static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    public record Line(BigDecimal gross, BigDecimal discount, BigDecimal tax, BigDecimal total) {}

    public static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    public static BigDecimal scale(BigDecimal v) {
        return nz(v).setScale(2, RoundingMode.HALF_UP);
    }

    public static Line calc(int qty, BigDecimal unitPrice, BigDecimal discountPercent, BigDecimal taxPercent) {
        BigDecimal gross = scale(nz(unitPrice).multiply(BigDecimal.valueOf(qty)));
        BigDecimal discount = scale(gross.multiply(nz(discountPercent)).divide(HUNDRED, 4, RoundingMode.HALF_UP));
        BigDecimal taxable = gross.subtract(discount);
        BigDecimal tax = scale(taxable.multiply(nz(taxPercent)).divide(HUNDRED, 4, RoundingMode.HALF_UP));
        return new Line(gross, discount, tax, taxable.add(tax));
    }

    /** Unit cost after line discount (tax excluded) - used for inventory valuation. */
    public static BigDecimal netUnitCost(BigDecimal unitPrice, BigDecimal discountPercent) {
        BigDecimal factor = BigDecimal.ONE.subtract(nz(discountPercent).divide(HUNDRED, 6, RoundingMode.HALF_UP));
        return nz(unitPrice).multiply(factor).setScale(4, RoundingMode.HALF_UP);
    }
}
