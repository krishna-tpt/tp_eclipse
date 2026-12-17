package com.erp.sales;

import com.erp.common.PricedDoc;
import com.erp.common.PricedLine;
import com.erp.master.Customer;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "sales_quotations")
@Getter
@Setter
public class SalesQuotation extends PricedDoc {
    public enum Status { DRAFT, SENT, ACCEPTED, REJECTED, CONVERTED }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Customer customer;
    @Column(name = "valid_until")
    private LocalDate validUntil;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.DRAFT;
    @Column(length = 500)
    private String remarks;

    @OneToMany(mappedBy = "quotation", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<Item> items = new ArrayList<>();

    @Entity(name = "SalesQuotationItem")
    @Table(name = "sales_quotation_items")
    @Getter
    @Setter
    public static class Item extends PricedLine {
        @ManyToOne(fetch = FetchType.LAZY, optional = false)
        private SalesQuotation quotation;
        private int quantity;
    }
}
