package com.erp.master;

import com.erp.common.PaymentMethod;
import com.erp.security.Perm;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/api/master")
@RequiredArgsConstructor
@Transactional
public class CompanySettingsController {
    private final CompanySettingsRepository repo;

    @GetMapping("/company-settings")
    public CompanySettings get() {
        return repo.findAll().stream().findFirst().orElseGet(() -> {
            CompanySettings s = new CompanySettings();
            s.setCompanyName("My Company");
            return repo.save(s);
        });
    }

    @PutMapping("/company-settings")
    @Perm.AdminOnly
    public CompanySettings update(@RequestBody CompanySettings body) {
        CompanySettings s = get();
        BeanUtils.copyProperties(body, s, "id", "createdAt", "updatedAt", "createdBy", "updatedBy");
        return s;
    }

    @GetMapping("/payment-methods")
    public List<PaymentMethod> paymentMethods() {
        return Arrays.asList(PaymentMethod.values());
    }
}
