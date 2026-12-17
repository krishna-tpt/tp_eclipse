package com.erp.sales;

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

/** Delivery challan. */
@Entity
@Table(name = "deliveries")
@Getter
@Setter
public class Delivery extends Doc {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sales_order_id")
    private SalesOrder salesOrder;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Warehouse warehouse;
    @Column(name = "delivery_date")
    private LocalDate deliveryDate;
    @Column(length = 500)
    private String remarks;
    private boolean invoiced;

    @ElementCollection
    @CollectionTable(name = "delivery_items", joinColumns = @JoinColumn(name = "delivery_id"))
    private List<Item> items = new ArrayList<>();

    @Embeddable
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Item {
        @Column(name = "so_item_id")
        private Long soItemId;
        @ManyToOne(fetch = FetchType.LAZY)
        private Product product;
        private int quantity;
    }
}
