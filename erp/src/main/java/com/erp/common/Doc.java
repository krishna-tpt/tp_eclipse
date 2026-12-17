package com.erp.common;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;

/** Base for every business document (PO, GRN, Invoice...). docNo is unique. */
@MappedSuperclass
@Getter
@Setter
public abstract class Doc extends BaseEntity {
    @Column(name = "doc_no", nullable = false, unique = true, length = 40)
    private String docNo;
}
