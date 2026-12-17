package com.erp.common;

import com.erp.master.Product;

import java.math.BigDecimal;

public record LineDto(Long id, Long productId, String productCode, String productName, int quantity,
                      BigDecimal unitPrice, BigDecimal discountPercent, BigDecimal taxPercent,
                      BigDecimal discountAmount, BigDecimal taxAmount, BigDecimal lineTotal) {
    public static LineDto of(PricedLine l, int qty) {
        Product p = l.getProduct();
        return new LineDto(l.getId(), p.getId(), p.getCode(), p.getName(), qty, l.getUnitPrice(),
                l.getDiscountPercent(), l.getTaxPercent(), l.getDiscountAmount(), l.getTaxAmount(), l.getLineTotal());
    }
}
