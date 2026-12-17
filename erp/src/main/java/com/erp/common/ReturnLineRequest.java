package com.erp.common;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record ReturnLineRequest(@NotNull Long productId, @Min(1) int quantity,
                                @DecimalMin("0.0") BigDecimal unitPrice, @DecimalMin("0.0") BigDecimal taxPercent) {
}
