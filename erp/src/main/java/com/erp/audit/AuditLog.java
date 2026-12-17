package com.erp.audit;

import com.erp.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "audit_logs")
@Getter
@Setter
public class AuditLog extends BaseEntity {
    @Column(length = 60)
    private String action;
    @Column(name = "entity_type", length = 60)
    private String entityType;
    @Column(name = "entity_id", length = 60)
    private String entityId;
    @Column(length = 1000)
    private String details;
}
