package com.erp.sales;

import com.erp.sales.SalesDtos.*;
import com.erp.security.Perm;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/sales")
@RequiredArgsConstructor
public class SalesController {
    private final SalesService service;

    @GetMapping("/availability")
    public AvailabilityDto availability(@RequestParam Long productId, @RequestParam Long warehouseId) {
        return service.availability(productId, warehouseId);
    }

    // ---------------- quotations
    @PostMapping("/quotations")
    @ResponseStatus(HttpStatus.CREATED)
    @Perm.SalesOps
    public SalesQuotationDto createQuotation(@Valid @RequestBody SalesQuotationRequest r) {
        return service.createQuotation(r);
    }

    @GetMapping("/quotations")
    public Page<SalesQuotationDto> quotations(Pageable p) {
        return service.listQuotations(p);
    }

    @PostMapping("/quotations/{id}/send")
    @Perm.SalesOps
    public SalesQuotationDto send(@PathVariable Long id) {
        return service.changeQuotationStatus(id, SalesQuotation.Status.DRAFT, SalesQuotation.Status.SENT);
    }

    @PostMapping("/quotations/{id}/accept")
    @Perm.SalesOps
    public SalesQuotationDto accept(@PathVariable Long id) {
        return service.markQuotationAccepted(id);
    }

    @PostMapping("/quotations/{id}/reject")
    @Perm.SalesOps
    public SalesQuotationDto rejectQuotation(@PathVariable Long id) {
        return service.changeQuotationStatus(id, SalesQuotation.Status.SENT, SalesQuotation.Status.REJECTED);
    }

    @PostMapping("/quotations/{id}/convert")
    @ResponseStatus(HttpStatus.CREATED)
    @Perm.SalesOps
    public SalesOrderDto convert(@PathVariable Long id, @RequestParam Long warehouseId) {
        return service.convertQuotation(id, warehouseId);
    }

    // ---------------- orders
    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    @Perm.SalesOps
    public SalesOrderDto createOrder(@Valid @RequestBody SalesOrderRequest r) {
        return service.createOrder(r);
    }

    @GetMapping("/orders")
    public Page<SalesOrderDto> orders(@RequestParam(required = false) SalesOrder.Status status, Pageable p) {
        return service.listOrders(status, p);
    }

    @GetMapping("/orders/{id}")
    public SalesOrderDto order(@PathVariable Long id) {
        return service.getOrder(id);
    }

    @PostMapping("/orders/{id}/submit")
    @Perm.SalesOps
    public SalesOrderDto submit(@PathVariable Long id) {
        return service.submitOrder(id);
    }

    @PostMapping("/orders/{id}/approve")
    @Perm.SalesApprove
    public SalesOrderDto approve(@PathVariable Long id) {
        return service.approveOrder(id);
    }

    @PostMapping("/orders/{id}/reject")
    @Perm.SalesApprove
    public SalesOrderDto reject(@PathVariable Long id, @Valid @RequestBody RejectRequest r) {
        return service.rejectOrder(id, r.reason());
    }

    @PostMapping("/orders/{id}/cancel")
    @Perm.SalesApprove
    public SalesOrderDto cancel(@PathVariable Long id) {
        return service.cancelOrder(id);
    }

    @PostMapping("/orders/{id}/close")
    @Perm.SalesApprove
    public SalesOrderDto close(@PathVariable Long id) {
        return service.closeOrder(id);
    }

    // ---------------- deliveries
    @PostMapping("/deliveries")
    @ResponseStatus(HttpStatus.CREATED)
    @Perm.Delivering
    public DeliveryDto createDelivery(@Valid @RequestBody DeliveryRequest r) {
        return service.createDelivery(r);
    }

    @GetMapping("/deliveries")
    public Page<DeliveryDto> deliveries(Pageable p) {
        return service.listDeliveries(p);
    }

    @GetMapping("/deliveries/{id}")
    public DeliveryDto delivery(@PathVariable Long id) {
        return service.getDelivery(id);
    }

    // ---------------- invoices
    @PostMapping("/invoices/from-delivery/{deliveryId}")
    @ResponseStatus(HttpStatus.CREATED)
    @Perm.SalesBilling
    public SalesInvoiceDto invoice(@PathVariable Long deliveryId,
                                   @RequestBody(required = false) InvoiceFromDeliveryRequest r) {
        return service.invoiceFromDelivery(deliveryId, r);
    }

    @GetMapping("/invoices")
    public Page<SalesInvoiceDto> invoices(@RequestParam(required = false) Long customerId, Pageable p) {
        return service.listInvoices(customerId, p);
    }

    @GetMapping("/invoices/{id}")
    public SalesInvoiceDto getInvoice(@PathVariable Long id) {
        return service.getInvoice(id);
    }

    // ---------------- returns
    @PostMapping("/returns")
    @ResponseStatus(HttpStatus.CREATED)
    @Perm.SalesOps
    public SalesReturnDto createReturn(@Valid @RequestBody SalesReturnRequest r) {
        return service.createReturn(r);
    }

    @GetMapping("/returns")
    public Page<SalesReturnDto> returns(@RequestParam(required = false) Long customerId, Pageable p) {
        return service.listReturns(customerId, p);
    }
}
