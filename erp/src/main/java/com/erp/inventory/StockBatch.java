package com.erp.inventory;

import com.erp.common.BaseEntity;
import com.erp.master.Product;
import com.erp.master.Warehouse;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(name = "stock_batches",
        uniqueConstraints = @UniqueConstraint(columnNames = {"product_id", "warehouse_id", "batch_no"}))
@Getter
@Setter
public class StockBatch extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Product product;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Warehouse warehouse;
    @Column(name = "batch_no", nullable = false, length = 60)
    private String batchNo;
    @Column(name = "expiry_date")
    private LocalDate expiryDate;
    private int quantity;
}
