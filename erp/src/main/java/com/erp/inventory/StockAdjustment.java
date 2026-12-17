package com.erp.inventory;

import com.erp.common.Doc;
import com.erp.master.Product;
import com.erp.master.Warehouse;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "stock_adjustments")
@Getter
@Setter
public class StockAdjustment extends Doc {
    public enum Type { MANUAL, PHYSICAL_COUNT }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Warehouse warehouse;
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Type type;
    @Column(length = 500)
    private String reason;

    @ElementCollection
    @CollectionTable(name = "stock_adjustment_items", joinColumns = @JoinColumn(name = "adjustment_id"))
    private List<Item> items = new ArrayList<>();

    @Embeddable
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Item {
        @ManyToOne(fetch = FetchType.LAZY)
        private Product product;
        @Column(name = "system_qty")
        private int systemQty;
        @Column(name = "counted_qty")
        private Integer countedQty;
        @Column(name = "quantity_change")
        private int quantityChange;
    }
}
