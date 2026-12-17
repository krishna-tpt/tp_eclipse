package com.erp.purchase;

import com.erp.common.Doc;
import com.erp.master.Product;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "purchase_requisitions")
@Getter
@Setter
public class PurchaseRequisition extends Doc {
    public enum Status { DRAFT, SUBMITTED, APPROVED, REJECTED, CONVERTED }

    @Column(name = "requested_by")
    private String requestedBy;
    @Column(name = "required_date")
    private LocalDate requiredDate;
    @Column(length = 500)
    private String remarks;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.DRAFT;
    @Column(name = "approved_by")
    private String approvedBy;
    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @ElementCollection
    @CollectionTable(name = "purchase_requisition_items", joinColumns = @JoinColumn(name = "requisition_id"))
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
        @Column(length = 300)
        private String remarks;
    }
}
