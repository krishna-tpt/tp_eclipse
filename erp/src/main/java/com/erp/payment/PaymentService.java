package com.erp.payment;

import com.erp.audit.AuditService;
import com.erp.common.*;
import com.erp.master.*;
import com.erp.payment.PaymentDtos.*;
import com.erp.purchase.PurchaseInvoice;
import com.erp.purchase.PurchaseInvoiceRepository;
import com.erp.purchase.PurchaseReturnRepository;
import com.erp.sales.SalesInvoice;
import com.erp.sales.SalesInvoiceRepository;
import com.erp.sales.SalesReturnRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class PaymentService {
    private final SupplierPaymentRepository supplierPayments;
    private final CustomerPaymentRepository customerPayments;
    private final PurchaseInvoiceRepository purchaseInvoices;
    private final SalesInvoiceRepository salesInvoices;
    private final PurchaseReturnRepository purchaseReturns;
    private final SalesReturnRepository salesReturns;
    private final SupplierRepository suppliers;
    private final CustomerRepository customers;
    private final CompanySettingsRepository settings;
    private final MasterLookup lookup;
    private final DocumentNumberService numbers;
    private final AuditService audit;

    // ============================================================ supplier payments
    public PaymentDto paySupplier(SupplierPaymentRequest r) {
        Supplier s = lookup.supplier(r.supplierId());
        SupplierPayment p = new SupplierPayment();
        p.setDocNo(numbers.next("SPAY"));
        p.setSupplier(s);
        p.setAmount(Pricing.scale(r.amount()));
        p.setMethod(r.method());
        p.setPaymentDate(r.paymentDate() == null ? LocalDate.now() : r.paymentDate());
        p.setReferenceNo(r.referenceNo());
        p.setRemarks(r.remarks());
        if (r.invoiceId() != null) {
            PurchaseInvoice inv = purchaseInvoices.lockById(r.invoiceId())
                    .orElseThrow(() -> new NotFoundException("Purchase invoice", r.invoiceId()));
            if (!inv.getSupplier().getId().equals(s.getId())) throw new BusinessException("Invoice does not belong to this supplier");
            if (p.getAmount().compareTo(inv.getBalance()) > 0)
                throw new BusinessException("Payment " + p.getAmount() + " exceeds invoice balance " + inv.getBalance());
            inv.setPaidAmount(inv.getPaidAmount().add(p.getAmount()));
            inv.setStatus(inv.getBalance().signum() == 0 ? PurchaseInvoice.Status.PAID : PurchaseInvoice.Status.PARTIALLY_PAID);
            p.setPurchaseInvoice(inv);
        }
        supplierPayments.save(p);
        audit.log("SUPPLIER_PAYMENT", "SupplierPayment", p.getDocNo(), s.getName() + " " + p.getAmount());
        return toDto(p);
    }

    @Transactional(readOnly = true)
    public Page<PaymentDto> supplierPayments(Long supplierId, Pageable pageable) {
        Page<SupplierPayment> page = supplierId == null ? supplierPayments.findAll(pageable)
                : supplierPayments.findBySupplierId(supplierId, pageable);
        return page.map(PaymentService::toDto);
    }

    @Transactional(readOnly = true)
    public BigDecimal supplierOutstandingAmount(Long supplierId) {
        Supplier s = suppliers.findById(supplierId).orElseThrow(() -> new NotFoundException("Supplier", supplierId));
        return Pricing.nz(s.getOpeningBalance())
                .add(Pricing.nz(purchaseInvoices.sumTotalBySupplier(supplierId)))
                .subtract(Pricing.nz(supplierPayments.sumBySupplier(supplierId)))
                .subtract(Pricing.nz(purchaseReturns.sumTotalBySupplier(supplierId)));
    }

    @Transactional(readOnly = true)
    public OutstandingDto supplierOutstanding(Long supplierId) {
        Supplier s = suppliers.findById(supplierId).orElseThrow(() -> new NotFoundException("Supplier", supplierId));
        List<OpenInvoiceDto> open = purchaseInvoices.findBySupplierIdAndStatusInOrderByDueDateAsc(supplierId,
                        EnumSet.of(PurchaseInvoice.Status.UNPAID, PurchaseInvoice.Status.PARTIALLY_PAID)).stream()
                .map(i -> new OpenInvoiceDto(i.getId(), i.getDocNo(), i.getInvoiceDate(), i.getDueDate(), i.getTotal(),
                        i.getPaidAmount(), i.getBalance(), overdue(i.getDueDate()))).toList();
        return new OutstandingDto(s.getId(), s.getName(), Pricing.scale(s.getOpeningBalance()),
                Pricing.scale(purchaseInvoices.sumTotalBySupplier(supplierId)),
                Pricing.scale(supplierPayments.sumBySupplier(supplierId)),
                Pricing.scale(purchaseReturns.sumTotalBySupplier(supplierId)),
                Pricing.scale(supplierOutstandingAmount(supplierId)), open);
    }

    // ============================================================ customer payments
    public PaymentDto collectFromCustomer(CustomerPaymentRequest r) {
        Customer c = lookup.customer(r.customerId());
        CustomerPayment p = new CustomerPayment();
        p.setDocNo(numbers.next("RCT"));
        p.setCustomer(c);
        p.setAmount(Pricing.scale(r.amount()));
        p.setMethod(r.method());
        p.setPaymentDate(r.paymentDate() == null ? LocalDate.now() : r.paymentDate());
        p.setReferenceNo(r.referenceNo());
        p.setRemarks(r.remarks());
        if (r.invoiceId() != null) {
            SalesInvoice inv = salesInvoices.lockById(r.invoiceId())
                    .orElseThrow(() -> new NotFoundException("Sales invoice", r.invoiceId()));
            if (!inv.getCustomer().getId().equals(c.getId())) throw new BusinessException("Invoice does not belong to this customer");
            if (p.getAmount().compareTo(inv.getBalance()) > 0)
                throw new BusinessException("Collection " + p.getAmount() + " exceeds invoice balance " + inv.getBalance());
            inv.setPaidAmount(inv.getPaidAmount().add(p.getAmount()));
            inv.setStatus(inv.getBalance().signum() == 0 ? SalesInvoice.Status.PAID : SalesInvoice.Status.PARTIALLY_PAID);
            p.setSalesInvoice(inv);
        }
        customerPayments.save(p);
        audit.log("CUSTOMER_PAYMENT", "CustomerPayment", p.getDocNo(), c.getName() + " " + p.getAmount());
        return toDto(p);
    }

    @Transactional(readOnly = true)
    public Page<PaymentDto> customerPayments(Long customerId, Pageable pageable) {
        Page<CustomerPayment> page = customerId == null ? customerPayments.findAll(pageable)
                : customerPayments.findByCustomerId(customerId, pageable);
        return page.map(PaymentService::toDto);
    }

    @Transactional(readOnly = true)
    public BigDecimal customerOutstandingAmount(Long customerId) {
        Customer c = customers.findById(customerId).orElseThrow(() -> new NotFoundException("Customer", customerId));
        return Pricing.nz(c.getOpeningBalance())
                .add(Pricing.nz(salesInvoices.sumTotalByCustomer(customerId)))
                .subtract(Pricing.nz(customerPayments.sumByCustomer(customerId)))
                .subtract(Pricing.nz(salesReturns.sumTotalByCustomer(customerId)));
    }

    @Transactional(readOnly = true)
    public OutstandingDto customerOutstanding(Long customerId) {
        Customer c = customers.findById(customerId).orElseThrow(() -> new NotFoundException("Customer", customerId));
        List<OpenInvoiceDto> open = salesInvoices.findByCustomerIdAndStatusInOrderByDueDateAsc(customerId,
                        EnumSet.of(SalesInvoice.Status.UNPAID, SalesInvoice.Status.PARTIALLY_PAID)).stream()
                .map(i -> new OpenInvoiceDto(i.getId(), i.getDocNo(), i.getInvoiceDate(), i.getDueDate(), i.getTotal(),
                        i.getPaidAmount(), i.getBalance(), overdue(i.getDueDate()))).toList();
        return new OutstandingDto(c.getId(), c.getName(), Pricing.scale(c.getOpeningBalance()),
                Pricing.scale(salesInvoices.sumTotalByCustomer(customerId)),
                Pricing.scale(customerPayments.sumByCustomer(customerId)),
                Pricing.scale(salesReturns.sumTotalByCustomer(customerId)),
                Pricing.scale(customerOutstandingAmount(customerId)), open);
    }

    @Transactional(readOnly = true)
    public ReceiptDto receipt(Long paymentId) {
        CustomerPayment p = customerPayments.findById(paymentId).orElseThrow(() -> new NotFoundException("Receipt", paymentId));
        CompanySettings cs = settings.findAll().stream().findFirst().orElse(new CompanySettings());
        return new ReceiptDto(p.getDocNo(), p.getPaymentDate(), cs.getCompanyName(), cs.getGstNumber(), cs.getAddress(),
                p.getCustomer().getName(), p.getCustomer().getGstNumber(),
                p.getSalesInvoice() == null ? null : p.getSalesInvoice().getDocNo(), p.getAmount(), p.getMethod(),
                p.getReferenceNo(), Pricing.scale(customerOutstandingAmount(p.getCustomer().getId())));
    }

    // ============================================================ helpers
    private static long overdue(LocalDate due) {
        return due == null ? 0 : Math.max(0, ChronoUnit.DAYS.between(due, LocalDate.now()));
    }

    static PaymentDto toDto(SupplierPayment p) {
        return new PaymentDto(p.getId(), p.getDocNo(), p.getSupplier().getId(), p.getSupplier().getName(),
                p.getPurchaseInvoice() == null ? null : p.getPurchaseInvoice().getId(),
                p.getPurchaseInvoice() == null ? null : p.getPurchaseInvoice().getDocNo(),
                p.getPurchaseInvoice() == null, p.getAmount(), p.getMethod(), p.getPaymentDate(), p.getReferenceNo(),
                p.getRemarks());
    }

    static PaymentDto toDto(CustomerPayment p) {
        return new PaymentDto(p.getId(), p.getDocNo(), p.getCustomer().getId(), p.getCustomer().getName(),
                p.getSalesInvoice() == null ? null : p.getSalesInvoice().getId(),
                p.getSalesInvoice() == null ? null : p.getSalesInvoice().getDocNo(),
                p.getSalesInvoice() == null, p.getAmount(), p.getMethod(), p.getPaymentDate(), p.getReferenceNo(),
                p.getRemarks());
    }
}
