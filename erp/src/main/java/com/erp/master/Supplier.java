package com.erp.master;

import com.erp.common.Activatable;
import com.erp.common.BaseEntity;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "suppliers")
@Getter
@Setter
public class Supplier extends BaseEntity implements Activatable {
    @NotBlank @Column(nullable = false, unique = true, length = 50)
    private String code;
    @NotBlank @Column(nullable = false)
    private String name;
    @Column(name = "contact_person")
    private String contactPerson;
    private String phone;
    private String email;
    @Column(name = "gst_number", length = 20)
    private String gstNumber;
    @Column(length = 500)
    private String address;
    @Column(name = "payment_terms_days")
    private int paymentTermsDays = 30;
    @Column(name = "opening_balance", precision = 19, scale = 2)
    private BigDecimal openingBalance = BigDecimal.ZERO;
    private boolean active = true;
}
