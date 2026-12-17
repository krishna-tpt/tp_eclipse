package com.erp.master;

import com.erp.common.Activatable;
import com.erp.common.BaseEntity;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "warehouses")
@Getter
@Setter
public class Warehouse extends BaseEntity implements Activatable {
    @NotBlank @Column(nullable = false, unique = true, length = 50)
    private String code;
    @NotBlank @Column(nullable = false)
    private String name;
    private String address;
    private boolean active = true;
}
