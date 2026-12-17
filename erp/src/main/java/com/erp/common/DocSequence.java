package com.erp.common;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "doc_sequences")
@Getter
@Setter
public class DocSequence {
    @Id
    @Column(name = "seq_key", length = 60)
    private String seqKey;

    @Column(name = "last_number", nullable = false)
    private long lastNumber;
}
