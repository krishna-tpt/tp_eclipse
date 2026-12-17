package com.erp.purchase;

import com.erp.audit.AuditService;
import com.erp.common.*;
import com.erp.inventory.InventoryService;
import com.erp.master.*;
import com.erp.purchase.PurchaseDtos.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional
public class PurchaseService {
    private final PurchaseRequisitionRepository requisitions;
    private final RfqRepository rfqs;
    private final PurchaseQuotationRepository quotations;
    private final PurchaseOrderRepository orders;
    private final GoodsReceiptRepository grns;
    private final PurchaseInvoiceRepository invoices;
    private final PurchaseReturnRepository returns;
    private final MasterLookup lookup;
    private final DocumentNumberService numbers;
    private final InventoryService inventory;
    private final AuditService audit;

    private static void require(boolean ok, String msg) {
        if (!ok) throw new BusinessException(msg);
    }

    private PurchaseRequisition requisition(Long id) {
        return requisitions.findById(id).orElseThrow(() -> new NotFoundException("Requisition", id));
    }

    private PurchaseOrder order(Long id) {
        return orders.findById(id).orElseThrow(() -> new NotFoundException("Purchase order", id));
    }

    // =============================================================== 1. REQUISITION
    public RequisitionDto createRequisition(RequisitionRequest r) {
        PurchaseRequisition pr = new PurchaseRequisition();
        pr.setDocNo(numbers.next("PR"));
        pr.setRequestedBy(CurrentUser.name());
        pr.setRequiredDate(r.requiredDate());
        pr.setRemarks(r.remarks());
        for (ReqItemReq i : r.items()) {
            pr.getItems().add(new PurchaseRequisition.Item(lookup.product(i.productId()), i.quantity(), i.remarks()));
        }
        return PurchaseDtos.toDto(requisitions.save(pr));
    }

    public RequisitionDto submitRequisition(Long id) {
        PurchaseRequisition pr = requisition(id);
        require(pr.getStatus() == PurchaseRequisition.Status.DRAFT, "Only DRAFT requisition can be submitted");
        pr.setStatus(PurchaseRequisition.Status.SUBMITTED);
        return PurchaseDtos.toDto(pr);
    }

    public RequisitionDto approveRequisition(Long id) {
        PurchaseRequisition pr = requisition(id);
        require(pr.getStatus() == PurchaseRequisition.Status.SUBMITTED, "Only SUBMITTED requisition can be approved");
        pr.setStatus(PurchaseRequisition.Status.APPROVED);
        pr.setApprovedBy(CurrentUser.name());
        audit.log("APPROVE", "PurchaseRequisition", pr.getDocNo(), null);
        return PurchaseDtos.toDto(pr);
    }

    public RequisitionDto rejectRequisition(Long id, String reason) {
        PurchaseRequisition pr = requisition(id);
        require(pr.getStatus() == PurchaseRequisition.Status.SUBMITTED, "Only SUBMITTED requisition can be rejected");
        pr.setStatus(PurchaseRequisition.Status.REJECTED);
        pr.setApprovedBy(CurrentUser.name());
        pr.setRejectionReason(reason);
        audit.log("REJECT", "PurchaseRequisition", pr.getDocNo(), reason);
        return PurchaseDtos.toDto(pr);
    }

    @Transactional(readOnly = true)
    public Page<RequisitionDto> listRequisitions(PurchaseRequisition.Status status, Pageable p) {
        Page<PurchaseRequisition> page = status == null ? requisitions.findAll(p) : requisitions.findByStatus(status, p);
        return page.map(PurchaseDtos::toDto);
    }

    @Transactional(readOnly = true)
    public RequisitionDto getRequisition(Long id) {
        return PurchaseDtos.toDto(requisition(id));
    }

    // =============================================================== 2. RFQ + QUOTATIONS
    public RfqDto createRfq(RfqRequest r) {
        PurchaseRequisition pr = requisition(r.requisitionId());
        require(pr.getStatus() == PurchaseRequisition.Status.APPROVED, "RFQ can be created only for an APPROVED requisition");
        Rfq rfq = new Rfq();
        rfq.setDocNo(numbers.next("RFQ"));
        rfq.setRequisition(pr);
        rfq.setDueDate(r.dueDate());
        for (Long sid : new LinkedHashSet<>(r.supplierIds())) rfq.getSuppliers().add(lookup.supplier(sid));
        return PurchaseDtos.toDto(rfqs.save(rfq));
    }

    @Transactional(readOnly = true)
    public Page<RfqDto> listRfqs(Pageable p) {
        return rfqs.findAll(p).map(PurchaseDtos::toDto);
    }

    @Transactional(readOnly = true)
    public RfqDto getRfq(Long id) {
        return PurchaseDtos.toDto(rfqs.findById(id).orElseThrow(() -> new NotFoundException("RFQ", id)));
    }

    public QuotationDto createQuotation(QuotationRequest r) {
        Rfq rfq = rfqs.findById(r.rfqId()).orElseThrow(() -> new NotFoundException("RFQ", r.rfqId()));
        require(rfq.getStatus() == Rfq.Status.OPEN, "RFQ is closed");
        Supplier s = lookup.supplier(r.supplierId());
        require(rfq.getSuppliers().stream().anyMatch(x -> x.getId().equals(s.getId())), "Supplier is not part of this RFQ");
        require(!quotations.existsByRfqIdAndSupplierId(rfq.getId(), s.getId()), "Quotation already recorded for this supplier");

        PurchaseQuotation q = new PurchaseQuotation();
        q.setDocNo(numbers.next("QTN"));
        q.setRfq(rfq);
        q.setSupplier(s);
        q.setValidUntil(r.validUntil());
        for (LineRequest lr : r.items()) {
            PurchaseQuotation.Item it = new PurchaseQuotation.Item();
            it.setQuotation(q);
            it.setQuantity(lr.quantity());
            LineFactory.apply(it, lr, lookup.product(lr.productId()), false);
            q.getItems().add(it);
        }
        q.applyTotals(q.getItems());
        return PurchaseDtos.toDto(quotations.save(q));
    }

    @Transactional(readOnly = true)
    public List<QuotationDto> listQuotations(Long rfqId) {
        return quotations.findByRfqId(rfqId).stream().map(PurchaseDtos::toDto).toList();
    }

    @Transactional(readOnly = true)
    public ComparisonDto compare(Long rfqId) {
        List<PurchaseQuotation> qs = quotations.findByRfqId(rfqId);
        List<QuoteSummary> summaries = new ArrayList<>();
        Map<Long, ProductBest> best = new LinkedHashMap<>();
        PurchaseQuotation lowest = null;
        for (PurchaseQuotation q : qs) {
            summaries.add(new QuoteSummary(q.getId(), q.getDocNo(), q.getSupplier().getId(), q.getSupplier().getName(),
                    q.getTotal(), q.getValidUntil(), q.getStatus()));
            if (lowest == null || q.getTotal().compareTo(lowest.getTotal()) < 0) lowest = q;
            for (PurchaseQuotation.Item i : q.getItems()) {
                BigDecimal net = Pricing.netUnitCost(i.getUnitPrice(), i.getDiscountPercent());
                ProductBest cur = best.get(i.getProduct().getId());
                if (cur == null || net.compareTo(cur.bestNetUnitPrice()) < 0) {
                    best.put(i.getProduct().getId(), new ProductBest(i.getProduct().getId(), i.getProduct().getCode(),
                            i.getProduct().getName(), net, q.getSupplier().getId(), q.getSupplier().getName(), q.getId()));
                }
            }
        }
        return new ComparisonDto(rfqId, summaries, lowest == null ? null : lowest.getId(), new ArrayList<>(best.values()));
    }

    public QuotationDto selectQuotation(Long id) {
        PurchaseQuotation q = quotations.findById(id).orElseThrow(() -> new NotFoundException("Quotation", id));
        require(q.getStatus() == PurchaseQuotation.Status.RECEIVED, "Quotation is already " + q.getStatus());
        for (PurchaseQuotation other : quotations.findByRfqId(q.getRfq().getId())) {
            other.setStatus(other.getId().equals(q.getId()) ? PurchaseQuotation.Status.SELECTED : PurchaseQuotation.Status.REJECTED);
        }
        q.getRfq().setStatus(Rfq.Status.CLOSED);
        audit.log("SELECT_QUOTATION", "PurchaseQuotation", q.getDocNo(), q.getSupplier().getName());
        return PurchaseDtos.toDto(q);
    }

    // =============================================================== 3. PURCHASE ORDER
    public PurchaseOrderDto createOrder(PurchaseOrderRequest r) {
        PurchaseOrder po = new PurchaseOrder();
        po.setDocNo(numbers.next("PO"));
        po.setSupplier(lookup.supplier(r.supplierId()));
        po.setWarehouse(lookup.warehouse(r.warehouseId()));
        po.setOrderDate(r.orderDate() == null ? LocalDate.now() : r.orderDate());
        po.setExpectedDate(r.expectedDate());
        po.setRemarks(r.remarks());
        if (r.requisitionId() != null) {
            PurchaseRequisition pr = requisition(r.requisitionId());
            require(pr.getStatus() == PurchaseRequisition.Status.APPROVED, "Requisition must be APPROVED");
            po.setRequisition(pr);
            pr.setStatus(PurchaseRequisition.Status.CONVERTED);
        }
        for (LineRequest lr : r.items()) {
            PurchaseOrder.Item it = new PurchaseOrder.Item();
            it.setPurchaseOrder(po);
            it.setOrderedQty(lr.quantity());
            LineFactory.apply(it, lr, lookup.product(lr.productId()), false);
            po.getItems().add(it);
        }
        po.applyTotals(po.getItems());
        return PurchaseDtos.toDto(orders.save(po));
    }

    public PurchaseOrderDto createOrderFromQuotation(Long quotationId, Long warehouseId, LocalDate expectedDate) {
        PurchaseQuotation q = quotations.findById(quotationId).orElseThrow(() -> new NotFoundException("Quotation", quotationId));
        require(q.getStatus() == PurchaseQuotation.Status.SELECTED, "Select the quotation first");
        require(!orders.existsByQuotationId(quotationId), "Purchase order already created from this quotation");
        PurchaseOrder po = new PurchaseOrder();
        po.setDocNo(numbers.next("PO"));
        po.setSupplier(q.getSupplier());
        po.setWarehouse(lookup.warehouse(warehouseId));
        po.setOrderDate(LocalDate.now());
        po.setExpectedDate(expectedDate);
        po.setQuotation(q);
        PurchaseRequisition pr = q.getRfq().getRequisition();
        po.setRequisition(pr);
        pr.setStatus(PurchaseRequisition.Status.CONVERTED);
        for (PurchaseQuotation.Item qi : q.getItems()) {
            PurchaseOrder.Item it = new PurchaseOrder.Item();
            it.setPurchaseOrder(po);
            it.setProduct(qi.getProduct());
            it.setOrderedQty(qi.getQuantity());
            it.setUnitPrice(qi.getUnitPrice());
            it.setDiscountPercent(qi.getDiscountPercent());
            it.setTaxPercent(qi.getTaxPercent());
            it.recalc(qi.getQuantity());
            po.getItems().add(it);
        }
        po.applyTotals(po.getItems());
        return PurchaseDtos.toDto(orders.save(po));
    }

    public PurchaseOrderDto submitOrder(Long id) {
        PurchaseOrder po = order(id);
        require(po.getStatus() == PurchaseOrder.Status.DRAFT, "Only DRAFT order can be submitted");
        po.setStatus(PurchaseOrder.Status.PENDING_APPROVAL);
        return PurchaseDtos.toDto(po);
    }

    public PurchaseOrderDto approveOrder(Long id) {
        PurchaseOrder po = order(id);
        require(po.getStatus() == PurchaseOrder.Status.PENDING_APPROVAL, "Order is not waiting for approval");
        po.setStatus(PurchaseOrder.Status.APPROVED);
        po.setApprovedBy(CurrentUser.name());
        audit.log("APPROVE", "PurchaseOrder", po.getDocNo(), "total " + po.getTotal());
        return PurchaseDtos.toDto(po);
    }

    public PurchaseOrderDto rejectOrder(Long id, String reason) {
        PurchaseOrder po = order(id);
        require(po.getStatus() == PurchaseOrder.Status.PENDING_APPROVAL, "Order is not waiting for approval");
        po.setStatus(PurchaseOrder.Status.REJECTED);
        po.setApprovedBy(CurrentUser.name());
        audit.log("REJECT", "PurchaseOrder", po.getDocNo(), reason);
        return PurchaseDtos.toDto(po);
    }

    public PurchaseOrderDto cancelOrder(Long id) {
        PurchaseOrder po = orders.lockById(id).orElseThrow(() -> new NotFoundException("Purchase order", id));
        require(EnumSet.of(PurchaseOrder.Status.DRAFT, PurchaseOrder.Status.PENDING_APPROVAL, PurchaseOrder.Status.APPROVED)
                .contains(po.getStatus()), "Order cannot be cancelled in status " + po.getStatus());
        require(po.getItems().stream().allMatch(i -> i.getReceivedQty() == 0), "Goods already received - use Close instead");
        po.setStatus(PurchaseOrder.Status.CANCELLED);
        audit.log("CANCEL", "PurchaseOrder", po.getDocNo(), null);
        return PurchaseDtos.toDto(po);
    }

    /** Stop waiting for the pending quantity of a partially received order. */
    public PurchaseOrderDto closeOrder(Long id) {
        PurchaseOrder po = orders.lockById(id).orElseThrow(() -> new NotFoundException("Purchase order", id));
        require(po.getStatus() == PurchaseOrder.Status.APPROVED || po.getStatus() == PurchaseOrder.Status.PARTIALLY_RECEIVED,
                "Order cannot be closed in status " + po.getStatus());
        po.setStatus(PurchaseOrder.Status.CLOSED);
        audit.log("CLOSE", "PurchaseOrder", po.getDocNo(), null);
        return PurchaseDtos.toDto(po);
    }

    @Transactional(readOnly = true)
    public Page<PurchaseOrderDto> listOrders(PurchaseOrder.Status status, Pageable p) {
        Page<PurchaseOrder> page = status == null ? orders.findAll(p) : orders.findByStatus(status, p);
        return page.map(PurchaseDtos::toDto);
    }

    @Transactional(readOnly = true)
    public PurchaseOrderDto getOrder(Long id) {
        return PurchaseDtos.toDto(order(id));
    }

    // =============================================================== 4. GRN (goods receipt)
    /**
     * Example: PO 100, received 80, damaged 5 => accepted 75, pending 20.
     * Only accepted qty goes to sellable stock, damaged goes to the damaged bucket, rejected is only recorded.
     */
    public GrnDto createGrn(GrnRequest r) {
        PurchaseOrder po = orders.lockById(r.purchaseOrderId())      // serialises parallel receipts on same PO
                .orElseThrow(() -> new NotFoundException("Purchase order", r.purchaseOrderId()));
        require(po.getStatus() == PurchaseOrder.Status.APPROVED || po.getStatus() == PurchaseOrder.Status.PARTIALLY_RECEIVED,
                "Goods can be received only against an APPROVED / PARTIALLY_RECEIVED order (current: " + po.getStatus() + ")");
        require(!grns.existsByPurchaseOrderIdAndReferenceNo(po.getId(), r.referenceNo()),
                "Duplicate GRN: reference " + r.referenceNo() + " is already posted for this purchase order");

        GoodsReceipt g = new GoodsReceipt();
        g.setDocNo(numbers.next("GRN"));
        g.setPurchaseOrder(po);
        g.setWarehouse(po.getWarehouse());
        g.setReferenceNo(r.referenceNo());
        g.setReceiptDate(r.receiptDate() == null ? LocalDate.now() : r.receiptDate());
        g.setRemarks(r.remarks());

        Set<Long> seen = new HashSet<>();
        for (GrnItemReq ir : r.items()) {
            require(seen.add(ir.poItemId()), "Same PO line repeated in one GRN");
            PurchaseOrder.Item pi = po.getItems().stream().filter(x -> x.getId().equals(ir.poItemId())).findFirst()
                    .orElseThrow(() -> new BusinessException("PO line " + ir.poItemId() + " does not belong to " + po.getDocNo()));
            int received = ir.acceptedQty() + ir.damagedQty() + ir.rejectedQty();
            require(received > 0, "Received quantity must be > 0 for " + pi.getProduct().getCode());
            require(received <= pi.getPendingQty(), "Over-receipt for " + pi.getProduct().getCode()
                    + ": pending " + pi.getPendingQty() + ", received " + received);

            pi.setReceivedQty(pi.getReceivedQty() + received);
            pi.setAcceptedQty(pi.getAcceptedQty() + ir.acceptedQty());
            pi.setDamagedQty(pi.getDamagedQty() + ir.damagedQty());
            pi.setRejectedQty(pi.getRejectedQty() + ir.rejectedQty());

            if (ir.acceptedQty() > 0) {
                inventory.receive(pi.getProduct().getId(), po.getWarehouse().getId(), ir.acceptedQty(),
                        Pricing.netUnitCost(pi.getUnitPrice(), pi.getDiscountPercent()), ir.batchNo(), ir.expiryDate(),
                        "GRN", g.getDocNo());
            }
            if (ir.damagedQty() > 0) {
                inventory.receiveDamaged(pi.getProduct().getId(), po.getWarehouse().getId(), ir.damagedQty(), "GRN", g.getDocNo());
            }
            g.getItems().add(new GoodsReceipt.Item(pi.getId(), pi.getProduct(), received, ir.acceptedQty(),
                    ir.damagedQty(), ir.rejectedQty(), ir.batchNo(), ir.expiryDate()));
        }
        boolean complete = po.getItems().stream().allMatch(i -> i.getReceivedQty() >= i.getOrderedQty());
        po.setStatus(complete ? PurchaseOrder.Status.RECEIVED : PurchaseOrder.Status.PARTIALLY_RECEIVED);
        grns.save(g);
        audit.log("GRN_POSTED", "GoodsReceipt", g.getDocNo(), "PO " + po.getDocNo());
        return PurchaseDtos.toDto(g);
    }

    @Transactional(readOnly = true)
    public Page<GrnDto> listGrns(Pageable p) {
        return grns.findAll(p).map(PurchaseDtos::toDto);
    }

    @Transactional(readOnly = true)
    public GrnDto getGrn(Long id) {
        return PurchaseDtos.toDto(grns.findById(id).orElseThrow(() -> new NotFoundException("GRN", id)));
    }

    // =============================================================== 5. PURCHASE INVOICE
    public PurchaseInvoiceDto invoiceFromGrn(Long grnId, InvoiceFromGrnRequest r) {
        GoodsReceipt g = grns.findById(grnId).orElseThrow(() -> new NotFoundException("GRN", grnId));
        require(!g.isInvoiced() && !invoices.existsByGrnId(grnId), "This GRN is already invoiced");
        PurchaseOrder po = g.getPurchaseOrder();

        PurchaseInvoice inv = new PurchaseInvoice();
        inv.setDocNo(numbers.next("PINV"));
        inv.setSupplier(po.getSupplier());
        inv.setPurchaseOrder(po);
        inv.setGrn(g);
        inv.setSupplierInvoiceNo(r.supplierInvoiceNo());
        inv.setInvoiceDate(r.invoiceDate() == null ? LocalDate.now() : r.invoiceDate());
        inv.setDueDate(r.dueDate() != null ? r.dueDate() : inv.getInvoiceDate().plusDays(po.getSupplier().getPaymentTermsDays()));

        for (GoodsReceipt.Item gi : g.getItems()) {
            if (gi.getAcceptedQty() <= 0) continue;     // only accepted goods are billed
            PurchaseOrder.Item pi = po.getItems().stream().filter(x -> x.getId().equals(gi.getPoItemId())).findFirst().orElseThrow();
            PurchaseInvoice.Item line = new PurchaseInvoice.Item();
            line.setInvoice(inv);
            line.setProduct(gi.getProduct());
            line.setQuantity(gi.getAcceptedQty());
            line.setUnitPrice(pi.getUnitPrice());
            line.setDiscountPercent(pi.getDiscountPercent());
            line.setTaxPercent(pi.getTaxPercent());
            line.recalc(gi.getAcceptedQty());
            inv.getItems().add(line);
        }
        require(!inv.getItems().isEmpty(), "GRN has no accepted quantity to invoice");
        inv.applyTotals(inv.getItems());
        g.setInvoiced(true);
        invoices.save(inv);
        audit.log("PURCHASE_INVOICE", "PurchaseInvoice", inv.getDocNo(), "total " + inv.getTotal());
        return PurchaseDtos.toDto(inv);
    }

    @Transactional(readOnly = true)
    public Page<PurchaseInvoiceDto> listInvoices(Long supplierId, Pageable p) {
        Page<PurchaseInvoice> page = supplierId == null ? invoices.findAll(p) : invoices.findBySupplierId(supplierId, p);
        return page.map(PurchaseDtos::toDto);
    }

    @Transactional(readOnly = true)
    public PurchaseInvoiceDto getInvoice(Long id) {
        return PurchaseDtos.toDto(invoices.findById(id).orElseThrow(() -> new NotFoundException("Purchase invoice", id)));
    }

    // =============================================================== 6. PURCHASE RETURN
    public PurchaseReturnDto createReturn(PurchaseReturnRequest r) {
        Supplier s = lookup.supplier(r.supplierId());
        Warehouse w = lookup.warehouse(r.warehouseId());
        PurchaseReturn pr = new PurchaseReturn();
        pr.setDocNo(numbers.next("PRET"));
        pr.setSupplier(s);
        pr.setWarehouse(w);
        pr.setReturnDate(LocalDate.now());
        pr.setReason(r.reason());
        if (r.invoiceId() != null) {
            PurchaseInvoice inv = invoices.findById(r.invoiceId()).orElseThrow(() -> new NotFoundException("Purchase invoice", r.invoiceId()));
            require(inv.getSupplier().getId().equals(s.getId()), "Invoice does not belong to this supplier");
            pr.setInvoice(inv);
        }
        BigDecimal tax = BigDecimal.ZERO, total = BigDecimal.ZERO;
        for (ReturnLineRequest lr : r.items()) {
            Product p = lookup.product(lr.productId());
            BigDecimal price = lr.unitPrice() != null ? lr.unitPrice() : Pricing.nz(p.getPurchasePrice());
            BigDecimal taxPct = lr.taxPercent() != null ? lr.taxPercent() : Pricing.nz(p.getTaxPercent());
            Pricing.Line calc = Pricing.calc(lr.quantity(), price, BigDecimal.ZERO, taxPct);
            inventory.returnToSupplier(p.getId(), w.getId(), lr.quantity(), "PURCHASE_RETURN", pr.getDocNo());
            ReturnLine line = new ReturnLine();
            line.setProduct(p);
            line.setQuantity(lr.quantity());
            line.setUnitPrice(price);
            line.setTaxPercent(taxPct);
            line.setTaxAmount(calc.tax());
            line.setAmount(calc.total());
            pr.getItems().add(line);
            tax = tax.add(calc.tax());
            total = total.add(calc.total());
        }
        pr.setTaxTotal(Pricing.scale(tax));
        pr.setTotalAmount(Pricing.scale(total));
        returns.save(pr);
        audit.log("PURCHASE_RETURN", "PurchaseReturn", pr.getDocNo(), r.reason());
        return PurchaseDtos.toDto(pr);
    }

    @Transactional(readOnly = true)
    public Page<PurchaseReturnDto> listReturns(Long supplierId, Pageable p) {
        Page<PurchaseReturn> page = supplierId == null ? returns.findAll(p) : returns.findBySupplierId(supplierId, p);
        return page.map(PurchaseDtos::toDto);
    }
}
