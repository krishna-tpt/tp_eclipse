package com.erp.purchase;

import com.erp.common.Doc;
import com.erp.master.Supplier;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "rfqs")
@Getter
@Setter
public class Rfq extends Doc {
    public enum Status { OPEN, CLOSED }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private PurchaseRequisition requisition;
    @ManyToMany
    @JoinTable(name = "rfq_suppliers", joinColumns = @JoinColumn(name = "rfq_id"),
            inverseJoinColumns = @JoinColumn(name = "supplier_id"))
    private Set<Supplier> suppliers = new LinkedHashSet<>();
    @Column(name = "due_date")
    private LocalDate dueDate;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.OPEN;
}
