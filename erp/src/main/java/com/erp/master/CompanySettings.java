package com.erp.master;

import com.erp.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "company_settings")
@Getter
@Setter
public class CompanySettings extends BaseEntity {
    @Column(name = "company_name")
    private String companyName;
    @Column(name = "gst_number", length = 20)
    private String gstNumber;
    @Column(length = 500)
    private String address;
    private String phone;
    private String email;
    @Column(length = 10)
    private String currency = "INR";
    @Column(name = "invoice_terms", length = 1000)
    private String invoiceTerms;
}
