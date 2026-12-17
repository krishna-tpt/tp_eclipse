package com.erp.purchase;

import com.erp.purchase.PurchaseDtos.*;
import com.erp.security.Perm;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/purchase")
@RequiredArgsConstructor
public class PurchaseController {
    private final PurchaseService service;

    // ---------------- requisitions
    @PostMapping("/requisitions")
    @ResponseStatus(HttpStatus.CREATED)
    @Perm.PurchaseOps
    public RequisitionDto createRequisition(@Valid @RequestBody RequisitionRequest r) {
        return service.createRequisition(r);
    }

    @GetMapping("/requisitions")
    public Page<RequisitionDto> requisitions(@RequestParam(required = false) PurchaseRequisition.Status status, Pageable p) {
        return service.listRequisitions(status, p);
    }

    @GetMapping("/requisitions/{id}")
    public RequisitionDto requisition(@PathVariable Long id) {
        return service.getRequisition(id);
    }

    @PostMapping("/requisitions/{id}/submit")
    @Perm.PurchaseOps
    public RequisitionDto submitRequisition(@PathVariable Long id) {
        return service.submitRequisition(id);
    }

    @PostMapping("/requisitions/{id}/approve")
    @Perm.PurchaseApprove
    public RequisitionDto approveRequisition(@PathVariable Long id) {
        return service.approveRequisition(id);
    }

    @PostMapping("/requisitions/{id}/reject")
    @Perm.PurchaseApprove
    public RequisitionDto rejectRequisition(@PathVariable Long id, @Valid @RequestBody RejectRequest r) {
        return service.rejectRequisition(id, r.reason());
    }

    // ---------------- RFQ + quotations
    @PostMapping("/rfqs")
    @ResponseStatus(HttpStatus.CREATED)
    @Perm.PurchaseOps
    public RfqDto createRfq(@Valid @RequestBody RfqRequest r) {
        return service.createRfq(r);
    }

    @GetMapping("/rfqs")
    public Page<RfqDto> rfqs(Pageable p) {
        return service.listRfqs(p);
    }

    @GetMapping("/rfqs/{id}")
    public RfqDto rfq(@PathVariable Long id) {
        return service.getRfq(id);
    }

    @GetMapping("/rfqs/{id}/comparison")
    public ComparisonDto comparison(@PathVariable Long id) {
        return service.compare(id);
    }

    @PostMapping("/quotations")
    @ResponseStatus(HttpStatus.CREATED)
    @Perm.PurchaseOps
    public QuotationDto createQuotation(@Valid @RequestBody QuotationRequest r) {
        return service.createQuotation(r);
    }

    @GetMapping("/quotations")
    public List<QuotationDto> quotations(@RequestParam Long rfqId) {
        return service.listQuotations(rfqId);
    }

    @PostMapping("/quotations/{id}/select")
    @Perm.PurchaseApprove
    public QuotationDto selectQuotation(@PathVariable Long id) {
        return service.selectQuotation(id);
    }

    // ---------------- purchase orders
    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    @Perm.PurchaseOps
    public PurchaseOrderDto createOrder(@Valid @RequestBody PurchaseOrderRequest r) {
        return service.createOrder(r);
    }

    @PostMapping("/orders/from-quotation/{quotationId}")
    @ResponseStatus(HttpStatus.CREATED)
    @Perm.PurchaseOps
    public PurchaseOrderDto orderFromQuotation(@PathVariable Long quotationId, @RequestParam Long warehouseId,
                                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate expectedDate) {
        return service.createOrderFromQuotation(quotationId, warehouseId, expectedDate);
    }

    @GetMapping("/orders")
    public Page<PurchaseOrderDto> orders(@RequestParam(required = false) PurchaseOrder.Status status, Pageable p) {
        return service.listOrders(status, p);
    }

    @GetMapping("/orders/{id}")
    public PurchaseOrderDto order(@PathVariable Long id) {
        return service.getOrder(id);
    }

    @PostMapping("/orders/{id}/submit")
    @Perm.PurchaseOps
    public PurchaseOrderDto submitOrder(@PathVariable Long id) {
        return service.submitOrder(id);
    }

    @PostMapping("/orders/{id}/approve")
    @Perm.PurchaseApprove
    public PurchaseOrderDto approveOrder(@PathVariable Long id) {
        return service.approveOrder(id);
    }

    @PostMapping("/orders/{id}/reject")
    @Perm.PurchaseApprove
    public PurchaseOrderDto rejectOrder(@PathVariable Long id, @Valid @RequestBody RejectRequest r) {
        return service.rejectOrder(id, r.reason());
    }

    @PostMapping("/orders/{id}/cancel")
    @Perm.PurchaseApprove
    public PurchaseOrderDto cancelOrder(@PathVariable Long id) {
        return service.cancelOrder(id);
    }

    @PostMapping("/orders/{id}/close")
    @Perm.PurchaseApprove
    public PurchaseOrderDto closeOrder(@PathVariable Long id) {
        return service.closeOrder(id);
    }

    // ---------------- GRN
    @PostMapping("/grns")
    @ResponseStatus(HttpStatus.CREATED)
    @Perm.GoodsReceiving
    public GrnDto createGrn(@Valid @RequestBody GrnRequest r) {
        return service.createGrn(r);
    }

    @GetMapping("/grns")
    public Page<GrnDto> grns(Pageable p) {
        return service.listGrns(p);
    }

    @GetMapping("/grns/{id}")
    public GrnDto grn(@PathVariable Long id) {
        return service.getGrn(id);
    }

    // ---------------- invoices
    @PostMapping("/invoices/from-grn/{grnId}")
    @ResponseStatus(HttpStatus.CREATED)
    @Perm.PurchaseBilling
    public PurchaseInvoiceDto invoiceFromGrn(@PathVariable Long grnId, @Valid @RequestBody InvoiceFromGrnRequest r) {
        return service.invoiceFromGrn(grnId, r);
    }

    @GetMapping("/invoices")
    public Page<PurchaseInvoiceDto> invoices(@RequestParam(required = false) Long supplierId, Pageable p) {
        return service.listInvoices(supplierId, p);
    }

    @GetMapping("/invoices/{id}")
    public PurchaseInvoiceDto invoice(@PathVariable Long id) {
        return service.getInvoice(id);
    }

    // ---------------- returns
    @PostMapping("/returns")
    @ResponseStatus(HttpStatus.CREATED)
    @Perm.PurchaseOps
    public PurchaseReturnDto createReturn(@Valid @RequestBody PurchaseReturnRequest r) {
        return service.createReturn(r);
    }

    @GetMapping("/returns")
    public Page<PurchaseReturnDto> returns(@RequestParam(required = false) Long supplierId, Pageable p) {
        return service.listReturns(supplierId, p);
    }
}
