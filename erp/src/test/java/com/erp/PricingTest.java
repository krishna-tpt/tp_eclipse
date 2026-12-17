package com.erp;

import com.erp.common.Pricing;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PricingTest {
    @Test
    void calculatesDiscountAndGst() {
        // 10 x 1000 = 10000, 10% discount = 1000, taxable 9000, 18% GST = 1620, total 10620
        Pricing.Line l = Pricing.calc(10, new BigDecimal("1000"), new BigDecimal("10"), new BigDecimal("18"));
        assertEquals(new BigDecimal("10000.00"), l.gross());
        assertEquals(new BigDecimal("1000.00"), l.discount());
        assertEquals(new BigDecimal("1620.00"), l.tax());
        assertEquals(new BigDecimal("10620.00"), l.total());
    }

    @Test
    void netUnitCostAppliesDiscount() {
        assertEquals(new BigDecimal("90.0000"), Pricing.netUnitCost(new BigDecimal("100"), new BigDecimal("10")));
    }
}
