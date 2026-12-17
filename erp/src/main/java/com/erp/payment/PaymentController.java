package com.erp.payment;

import com.erp.payment.PaymentDtos.*;
import com.erp.security.Perm;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {
    private final PaymentService service;

    @PostMapping("/supplier")
    @ResponseStatus(HttpStatus.CREATED)
    @Perm.Finance
    public PaymentDto paySupplier(@Valid @RequestBody SupplierPaymentRequest r) {
        return service.paySupplier(r);
    }

    @GetMapping("/supplier")
    public Page<PaymentDto> supplierPayments(@RequestParam(required = false) Long supplierId, Pageable p) {
        return service.supplierPayments(supplierId, p);
    }

    @GetMapping("/supplier-outstanding/{supplierId}")
    public OutstandingDto supplierOutstanding(@PathVariable Long supplierId) {
        return service.supplierOutstanding(supplierId);
    }

    @PostMapping("/customer")
    @ResponseStatus(HttpStatus.CREATED)
    @Perm.Finance
    public PaymentDto collect(@Valid @RequestBody CustomerPaymentRequest r) {
        return service.collectFromCustomer(r);
    }

    @GetMapping("/customer")
    public Page<PaymentDto> customerPayments(@RequestParam(required = false) Long customerId, Pageable p) {
        return service.customerPayments(customerId, p);
    }

    @GetMapping("/customer-outstanding/{customerId}")
    public OutstandingDto customerOutstanding(@PathVariable Long customerId) {
        return service.customerOutstanding(customerId);
    }

    @GetMapping("/customer/{paymentId}/receipt")
    public ReceiptDto receipt(@PathVariable Long paymentId) {
        return service.receipt(paymentId);
    }
}
