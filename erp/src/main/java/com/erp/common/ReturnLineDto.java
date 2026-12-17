package com.erp.common;

import java.math.BigDecimal;

public record ReturnLineDto(Long productId, String productCode, String productName, int quantity,
                            BigDecimal unitPrice, BigDecimal taxPercent, BigDecimal taxAmount, BigDecimal amount) {
    public static ReturnLineDto of(ReturnLine l) {
        return new ReturnLineDto(l.getProduct().getId(), l.getProduct().getCode(), l.getProduct().getName(),
                l.getQuantity(), l.getUnitPrice(), l.getTaxPercent(), l.getTaxAmount(), l.getAmount());
    }
}
