package com.erp.inventory;

import com.erp.common.Doc;
import com.erp.master.Product;
import com.erp.master.Warehouse;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "stock_transfers")
@Getter
@Setter
public class StockTransfer extends Doc {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "from_warehouse_id")
    private Warehouse fromWarehouse;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "to_warehouse_id")
    private Warehouse toWarehouse;
    @Column(name = "transfer_date")
    private LocalDate transferDate;
    @Column(length = 500)
    private String remarks;

    @ElementCollection
    @CollectionTable(name = "stock_transfer_items", joinColumns = @JoinColumn(name = "transfer_id"))
    private List<Item> items = new ArrayList<>();

    @Embeddable
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Item {
        @ManyToOne(fetch = FetchType.LAZY)
        private Product product;
        private int quantity;
    }
}
