package com.erp.purchase;

import com.erp.common.PricedDoc;
import com.erp.common.PricedLine;
import com.erp.master.Supplier;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "purchase_quotations", uniqueConstraints = @UniqueConstraint(columnNames = {"rfq_id", "supplier_id"}))
@Getter
@Setter
public class PurchaseQuotation extends PricedDoc {
    public enum Status { RECEIVED, SELECTED, REJECTED }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Rfq rfq;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Supplier supplier;
    @Column(name = "valid_until")
    private LocalDate validUntil;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.RECEIVED;

    @OneToMany(mappedBy = "quotation", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<Item> items = new ArrayList<>();

    @Entity(name = "PurchaseQuotationItem")
    @Table(name = "purchase_quotation_items")
    @Getter
    @Setter
    public static class Item extends PricedLine {
        @ManyToOne(fetch = FetchType.LAZY, optional = false)
        private PurchaseQuotation quotation;
        private int quantity;
    }
}
