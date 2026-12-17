package com.erp.master;

import com.erp.common.Activatable;
import com.erp.common.BaseEntity;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "customers")
@Getter
@Setter
public class Customer extends BaseEntity implements Activatable {
    @NotBlank @Column(nullable = false, unique = true, length = 50)
    private String code;
    @NotBlank @Column(nullable = false)
    private String name;
    private String phone;
    private String email;
    @Column(name = "gst_number", length = 20)
    private String gstNumber;
    @Column(name = "billing_address", length = 500)
    private String billingAddress;
    @Column(name = "shipping_address", length = 500)
    private String shippingAddress;
    @Column(name = "credit_limit", precision = 19, scale = 2)
    private BigDecimal creditLimit = BigDecimal.ZERO;   // 0 = no limit
    @Column(name = "payment_terms_days")
    private int paymentTermsDays = 0;
    @Column(name = "opening_balance", precision = 19, scale = 2)
    private BigDecimal openingBalance = BigDecimal.ZERO;
    private boolean active = true;
}
