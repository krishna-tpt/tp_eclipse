package com.erp.inventory;

import com.erp.common.BaseEntity;
import com.erp.master.Product;
import com.erp.master.Warehouse;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/** Immutable stock ledger. Mistakes are fixed with a reversing entry, never by editing/deleting. */
@Entity
@Table(name = "stock_movements", indexes = {
        @Index(columnList = "product_id"), @Index(columnList = "warehouse_id"), @Index(columnList = "created_at")})
@Getter
@Setter
public class StockMovement extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Product product;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Warehouse warehouse;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private MovementType type;

    @Column(name = "physical_change")
    private int physicalChange;
    @Column(name = "reserved_change")
    private int reservedChange;
    @Column(name = "damaged_change")
    private int damagedChange;
    @Column(name = "physical_after")
    private int physicalAfter;
    @Column(name = "reserved_after")
    private int reservedAfter;
    @Column(name = "unit_cost", precision = 19, scale = 4)
    private BigDecimal unitCost = BigDecimal.ZERO;

    @Column(name = "reference_type", length = 40)
    private String referenceType;
    @Column(name = "reference_no", length = 60)
    private String referenceNo;
    @Column(name = "batch_no", length = 60)
    private String batchNo;
    @Column(length = 500)
    private String remarks;
}
