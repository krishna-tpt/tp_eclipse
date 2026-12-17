package com.erp.common;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** Generic priced line from the client. Null price/tax => product defaults. */
public record LineRequest(
        @NotNull Long productId,
        @Min(1) int quantity,
        @DecimalMin("0.0") BigDecimal unitPrice,
        @DecimalMin("0.0") @DecimalMax("100.0") BigDecimal discountPercent,
        @DecimalMin("0.0") @DecimalMax("100.0") BigDecimal taxPercent) {
}
