package com.erp.master;

import com.erp.common.Activatable;
import com.erp.common.BaseEntity;
import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "tax_rates")
@Getter
@Setter
public class TaxRate extends BaseEntity implements Activatable {
    @NotBlank @Column(nullable = false, unique = true)
    private String name;
    @NotNull @DecimalMin("0.0") @DecimalMax("100.0")
    @Column(nullable = false, precision = 7, scale = 2)
    private BigDecimal percentage;
    private boolean active = true;
}
