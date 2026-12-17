package com.erp.notification;

import com.erp.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "notifications", indexes = @Index(columnList = "ref_key"))
@Getter
@Setter
public class Notification extends BaseEntity {
    @Column(length = 40)
    private String type;
    @Column(name = "ref_key", length = 100)
    private String refKey;
    @Column(length = 500)
    private String message;
    private boolean seen;
}
