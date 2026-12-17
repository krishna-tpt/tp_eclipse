package com.erp.master;

import com.erp.common.Activatable;
import com.erp.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "products")
@Getter
@Setter
public class Product extends BaseEntity implements Activatable {
    @Column(nullable = false, unique = true, length = 50)
    private String code;
    @Column(nullable = false)
    private String name;
    @ManyToOne(fetch = FetchType.EAGER)
    private Category category;
    @ManyToOne(fetch = FetchType.EAGER)
    private Brand brand;
    @ManyToOne(fetch = FetchType.EAGER)
    private Unit unit;
    @Column(unique = true, length = 60)
    private String barcode;
    @Column(length = 1000)
    private String description;
    @Column(name = "purchase_price", precision = 19, scale = 2)
    private BigDecimal purchasePrice = BigDecimal.ZERO;
    @Column(name = "selling_price", precision = 19, scale = 2)
    private BigDecimal sellingPrice = BigDecimal.ZERO;
    @Column(name = "tax_percent", precision = 7, scale = 2)
    private BigDecimal taxPercent = BigDecimal.ZERO;
    @Column(name = "min_stock_level")
    private int minStockLevel;
    @Column(name = "reorder_level")
    private int reorderLevel;
    private boolean active = true;
}
