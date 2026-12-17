package com.erp.inventory;

import com.erp.common.BaseEntity;
import com.erp.master.Product;
import com.erp.master.Warehouse;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/** One row per (product, warehouse). physical = on hand, reserved = promised to sales orders, damaged = separate bucket. */
@Entity
@Table(name = "inventory_stock",
        uniqueConstraints = @UniqueConstraint(columnNames = {"product_id", "warehouse_id"}),
        indexes = @Index(columnList = "warehouse_id"))
@Getter
@Setter
public class InventoryStock extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Product product;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Warehouse warehouse;

    @Column(name = "physical_qty")
    private int physicalQty;
    @Column(name = "reserved_qty")
    private int reservedQty;
    @Column(name = "damaged_qty")
    private int damagedQty;
    @Column(name = "avg_cost", precision = 19, scale = 4)
    private BigDecimal avgCost = BigDecimal.ZERO;

    @Version
    private Long version;

    public int getAvailableQty() {
        return physicalQty - reservedQty;
    }
}
