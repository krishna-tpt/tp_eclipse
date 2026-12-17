package com.erp.sales;

import com.erp.audit.AuditService;
import com.erp.common.*;
import com.erp.inventory.InventoryService;
import com.erp.master.*;
import com.erp.payment.PaymentService;
import com.erp.sales.SalesDtos.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional
public class SalesService {
    private final SalesQuotationRepository quotations;
    private final SalesOrderRepository orders;
    private final DeliveryRepository deliveries;
    private final SalesInvoiceRepository invoices;
    private final SalesReturnRepository returns;
    private final MasterLookup lookup;
    private final DocumentNumberService numbers;
    private final InventoryService inventory;
    private final PaymentService payments;
    private final AuditService audit;

    private static void require(boolean ok, String msg) {
        if (!ok) throw new BusinessException(msg);
    }

    private SalesQuotation quotation(Long id) {
        return quotations.findById(id).orElseThrow(() -> new NotFoundException("Sales quotation", id));
    }

    private SalesOrder order(Long id) {
        return orders.findById(id).orElseThrow(() -> new NotFoundException("Sales order", id));
    }

    private SalesOrder lockedOrder(Long id) {
        return orders.lockById(id).orElseThrow(() -> new NotFoundException("Sales order", id));
    }

    // =============================================================== availability
    @Transactional(readOnly = true)
    public AvailabilityDto availability(Long productId, Long warehouseId) {
        return new AvailabilityDto(productId, warehouseId, inventory.availableQty(productId, warehouseId));
    }

    // =============================================================== quotation
    public SalesQuotationDto createQuotation(SalesQuotationRequest r) {
        SalesQuotation q = new SalesQuotation();
        q.setDocNo(numbers.next("SQ"));
        q.setCustomer(lookup.customer(r.customerId()));
        q.setValidUntil(r.validUntil());
        q.setRemarks(r.remarks());
        for (LineRequest lr : r.items()) {
            SalesQuotation.Item it = new SalesQuotation.Item();
            it.setQuotation(q);
            it.setQuantity(lr.quantity());
            LineFactory.apply(it, lr, lookup.product(lr.productId()), true);
            q.getItems().add(it);
        }
        q.applyTotals(q.getItems());
        return SalesDtos.toDto(quotations.save(q));
    }

    public SalesQuotationDto changeQuotationStatus(Long id, SalesQuotation.Status from, SalesQuotation.Status to) {
        SalesQuotation q = quotation(id);
        require(q.getStatus() == from, "Quotation must be " + from + " (current: " + q.getStatus() + ")");
        q.setStatus(to);
        return SalesDtos.toDto(q);
    }

    public SalesQuotationDto markQuotationAccepted(Long id) {
        SalesQuotation q = quotation(id);
        require(q.getStatus() == SalesQuotation.Status.DRAFT || q.getStatus() == SalesQuotation.Status.SENT,
                "Quotation cannot be accepted in status " + q.getStatus());
        q.setStatus(SalesQuotation.Status.ACCEPTED);
        return SalesDtos.toDto(q);
    }

    public SalesOrderDto convertQuotation(Long id, Long warehouseId) {
        SalesQuotation q = quotation(id);
        require(q.getStatus() == SalesQuotation.Status.ACCEPTED || q.getStatus() == SalesQuotation.Status.SENT,
                "Only SENT / ACCEPTED quotation can be converted");
        require(!orders.existsByQuotationId(id), "Already converted");
        SalesOrder so = new SalesOrder();
        so.setDocNo(numbers.next("SO"));
        so.setCustomer(q.getCustomer());
        so.setWarehouse(lookup.warehouse(warehouseId));
        so.setQuotation(q);
        so.setOrderDate(LocalDate.now());
        for (SalesQuotation.Item qi : q.getItems()) {
            SalesOrder.Item it = new SalesOrder.Item();
            it.setSalesOrder(so);
            it.setProduct(qi.getProduct());
            it.setOrderedQty(qi.getQuantity());
            it.setUnitPrice(qi.getUnitPrice());
            it.setDiscountPercent(qi.getDiscountPercent());
            it.setTaxPercent(qi.getTaxPercent());
            it.recalc(qi.getQuantity());
            so.getItems().add(it);
        }
        so.applyTotals(so.getItems());
        q.setStatus(SalesQuotation.Status.CONVERTED);
        return SalesDtos.toDto(orders.save(so));
    }

    @Transactional(readOnly = true)
    public Page<SalesQuotationDto> listQuotations(Pageable p) {
        return quotations.findAll(p).map(SalesDtos::toDto);
    }

    // =============================================================== sales order
    public SalesOrderDto createOrder(SalesOrderRequest r) {
        SalesOrder so = new SalesOrder();
        so.setDocNo(numbers.next("SO"));
        so.setCustomer(lookup.customer(r.customerId()));
        so.setWarehouse(lookup.warehouse(r.warehouseId()));
        so.setOrderDate(r.orderDate() == null ? LocalDate.now() : r.orderDate());
        so.setExpectedDeliveryDate(r.expectedDeliveryDate());
        so.setRemarks(r.remarks());
        for (LineRequest lr : r.items()) {
            SalesOrder.Item it = new SalesOrder.Item();
            it.setSalesOrder(so);
            it.setOrderedQty(lr.quantity());
            LineFactory.apply(it, lr, lookup.product(lr.productId()), true);
            so.getItems().add(it);
        }
        so.applyTotals(so.getItems());
        return SalesDtos.toDto(orders.save(so));
    }

    public SalesOrderDto submitOrder(Long id) {
        SalesOrder so = order(id);
        require(so.getStatus() == SalesOrder.Status.DRAFT, "Only DRAFT order can be submitted");
        so.setStatus(SalesOrder.Status.PENDING_APPROVAL);
        return SalesDtos.toDto(so);
    }

    /** Approval = credit limit check + stock reservation (all or nothing). */
    public SalesOrderDto approveOrder(Long id) {
        SalesOrder so = lockedOrder(id);
        require(so.getStatus() == SalesOrder.Status.PENDING_APPROVAL, "Order is not waiting for approval");
        Customer c = so.getCustomer();
        BigDecimal limit = c.getCreditLimit();
        if (limit != null && limit.signum() > 0) {
            BigDecimal exposure = payments.customerOutstandingAmount(c.getId()).add(so.getTotal());
            if (exposure.compareTo(limit) > 0) {
                throw new BusinessException("Credit limit exceeded for " + c.getName() + ": limit " + limit
                        + ", outstanding + this order = " + exposure);
            }
        }
        for (SalesOrder.Item it : so.getItems()) {
            inventory.reserve(it.getProduct().getId(), so.getWarehouse().getId(), it.getOrderedQty(), "SALES_ORDER", so.getDocNo());
            it.setReservedQty(it.getOrderedQty());
        }
        so.setStatus(SalesOrder.Status.APPROVED);
        so.setApprovedBy(CurrentUser.name());
        audit.log("APPROVE", "SalesOrder", so.getDocNo(), "total " + so.getTotal());
        return SalesDtos.toDto(so);
    }

    public SalesOrderDto rejectOrder(Long id, String reason) {
        SalesOrder so = order(id);
        require(so.getStatus() == SalesOrder.Status.PENDING_APPROVAL, "Order is not waiting for approval");
        so.setStatus(SalesOrder.Status.REJECTED);
        so.setApprovedBy(CurrentUser.name());
        audit.log("REJECT", "SalesOrder", so.getDocNo(), reason);
        return SalesDtos.toDto(so);
    }

    private void releaseReservations(SalesOrder so) {
        for (SalesOrder.Item it : so.getItems()) {
            if (it.getReservedQty() > 0) {
                inventory.releaseReservation(it.getProduct().getId(), so.getWarehouse().getId(), it.getReservedQty(),
                        "SALES_ORDER", so.getDocNo());
                it.setReservedQty(0);
            }
        }
    }

    public SalesOrderDto cancelOrder(Long id) {
        SalesOrder so = lockedOrder(id);
        require(EnumSet.of(SalesOrder.Status.DRAFT, SalesOrder.Status.PENDING_APPROVAL, SalesOrder.Status.APPROVED)
                .contains(so.getStatus()), "Order cannot be cancelled in status " + so.getStatus());
        require(so.getItems().stream().allMatch(i -> i.getDeliveredQty() == 0), "Goods already delivered - use Close instead");
        releaseReservations(so);
        so.setStatus(SalesOrder.Status.CANCELLED);
        audit.log("CANCEL", "SalesOrder", so.getDocNo(), null);
        return SalesDtos.toDto(so);
    }

    /** Stop delivering the remaining quantity; releases remaining reservation. */
    public SalesOrderDto closeOrder(Long id) {
        SalesOrder so = lockedOrder(id);
        require(so.getStatus() == SalesOrder.Status.APPROVED || so.getStatus() == SalesOrder.Status.PARTIALLY_DELIVERED,
                "Order cannot be closed in status " + so.getStatus());
        releaseReservations(so);
        so.setStatus(SalesOrder.Status.CLOSED);
        audit.log("CLOSE", "SalesOrder", so.getDocNo(), null);
        return SalesDtos.toDto(so);
    }

    @Transactional(readOnly = true)
    public Page<SalesOrderDto> listOrders(SalesOrder.Status status, Pageable p) {
        Page<SalesOrder> page = status == null ? orders.findAll(p) : orders.findByStatus(status, p);
        return page.map(SalesDtos::toDto);
    }

    @Transactional(readOnly = true)
    public SalesOrderDto getOrder(Long id) {
        return SalesDtos.toDto(order(id));
    }

    // =============================================================== delivery challan
    /** Physical stock AND reserved stock both reduce on delivery. */
    public DeliveryDto createDelivery(DeliveryRequest r) {
        SalesOrder so = lockedOrder(r.salesOrderId());
        require(so.getStatus() == SalesOrder.Status.APPROVED || so.getStatus() == SalesOrder.Status.PARTIALLY_DELIVERED,
                "Delivery needs an APPROVED / PARTIALLY_DELIVERED order (current: " + so.getStatus() + ")");
        Delivery d = new Delivery();
        d.setDocNo(numbers.next("DC"));
        d.setSalesOrder(so);
        d.setWarehouse(so.getWarehouse());
        d.setDeliveryDate(r.deliveryDate() == null ? LocalDate.now() : r.deliveryDate());
        d.setRemarks(r.remarks());

        Set<Long> seen = new HashSet<>();
        for (DeliveryItemReq ir : r.items()) {
            require(seen.add(ir.soItemId()), "Same order line repeated in one delivery");
            SalesOrder.Item it = so.getItems().stream().filter(x -> x.getId().equals(ir.soItemId())).findFirst()
                    .orElseThrow(() -> new BusinessException("Order line " + ir.soItemId() + " does not belong to " + so.getDocNo()));
            require(ir.quantity() <= it.getReservedQty(), "Delivery qty " + ir.quantity() + " exceeds pending/reserved qty "
                    + it.getReservedQty() + " for " + it.getProduct().getCode());
            inventory.deliver(it.getProduct().getId(), so.getWarehouse().getId(), ir.quantity(), "DELIVERY", d.getDocNo());
            it.setDeliveredQty(it.getDeliveredQty() + ir.quantity());
            it.setReservedQty(it.getReservedQty() - ir.quantity());
            d.getItems().add(new Delivery.Item(it.getId(), it.getProduct(), ir.quantity()));
        }
        boolean complete = so.getItems().stream().allMatch(i -> i.getDeliveredQty() >= i.getOrderedQty());
        so.setStatus(complete ? SalesOrder.Status.DELIVERED : SalesOrder.Status.PARTIALLY_DELIVERED);
        deliveries.save(d);
        audit.log("DELIVERY", "Delivery", d.getDocNo(), "SO " + so.getDocNo());
        return SalesDtos.toDto(d);
    }

    @Transactional(readOnly = true)
    public Page<DeliveryDto> listDeliveries(Pageable p) {
        return deliveries.findAll(p).map(SalesDtos::toDto);
    }

    @Transactional(readOnly = true)
    public DeliveryDto getDelivery(Long id) {
        return SalesDtos.toDto(deliveries.findById(id).orElseThrow(() -> new NotFoundException("Delivery", id)));
    }

    // =============================================================== invoice
    public SalesInvoiceDto invoiceFromDelivery(Long deliveryId, InvoiceFromDeliveryRequest r) {
        Delivery d = deliveries.findById(deliveryId).orElseThrow(() -> new NotFoundException("Delivery", deliveryId));
        require(!d.isInvoiced() && !invoices.existsByDeliveryId(deliveryId), "This delivery is already invoiced");
        SalesOrder so = d.getSalesOrder();
        SalesInvoice inv = new SalesInvoice();
        inv.setDocNo(numbers.next("SINV"));
        inv.setCustomer(so.getCustomer());
        inv.setSalesOrder(so);
        inv.setDelivery(d);
        LocalDate date = r != null && r.invoiceDate() != null ? r.invoiceDate() : LocalDate.now();
        inv.setInvoiceDate(date);
        inv.setDueDate(r != null && r.dueDate() != null ? r.dueDate() : date.plusDays(so.getCustomer().getPaymentTermsDays()));
        for (Delivery.Item di : d.getItems()) {
            SalesOrder.Item si = so.getItems().stream().filter(x -> x.getId().equals(di.getSoItemId())).findFirst().orElseThrow();
            SalesInvoice.Item line = new SalesInvoice.Item();
            line.setInvoice(inv);
            line.setProduct(di.getProduct());
            line.setQuantity(di.getQuantity());
            line.setUnitPrice(si.getUnitPrice());
            line.setDiscountPercent(si.getDiscountPercent());
            line.setTaxPercent(si.getTaxPercent());
            line.recalc(di.getQuantity());
            inv.getItems().add(line);
        }
        inv.applyTotals(inv.getItems());
        d.setInvoiced(true);
        invoices.save(inv);
        audit.log("SALES_INVOICE", "SalesInvoice", inv.getDocNo(), "total " + inv.getTotal());
        return SalesDtos.toDto(inv);
    }

    @Transactional(readOnly = true)
    public Page<SalesInvoiceDto> listInvoices(Long customerId, Pageable p) {
        Page<SalesInvoice> page = customerId == null ? invoices.findAll(p) : invoices.findByCustomerId(customerId, p);
        return page.map(SalesDtos::toDto);
    }

    @Transactional(readOnly = true)
    public SalesInvoiceDto getInvoice(Long id) {
        return SalesDtos.toDto(invoices.findById(id).orElseThrow(() -> new NotFoundException("Sales invoice", id)));
    }

    // =============================================================== return
    public SalesReturnDto createReturn(SalesReturnRequest r) {
        Customer c = lookup.customer(r.customerId());
        Warehouse w = lookup.warehouse(r.warehouseId());
        SalesReturn sr = new SalesReturn();
        sr.setDocNo(numbers.next("SRET"));
        sr.setCustomer(c);
        sr.setWarehouse(w);
        sr.setReturnDate(LocalDate.now());
        sr.setReason(r.reason());
        if (r.invoiceId() != null) {
            SalesInvoice inv = invoices.findById(r.invoiceId()).orElseThrow(() -> new NotFoundException("Sales invoice", r.invoiceId()));
            require(inv.getCustomer().getId().equals(c.getId()), "Invoice does not belong to this customer");
            sr.setInvoice(inv);
        }
        BigDecimal tax = BigDecimal.ZERO, total = BigDecimal.ZERO;
        for (ReturnLineRequest lr : r.items()) {
            Product p = lookup.product(lr.productId());
            BigDecimal price = lr.unitPrice() != null ? lr.unitPrice() : Pricing.nz(p.getSellingPrice());
            BigDecimal taxPct = lr.taxPercent() != null ? lr.taxPercent() : Pricing.nz(p.getTaxPercent());
            Pricing.Line calc = Pricing.calc(lr.quantity(), price, BigDecimal.ZERO, taxPct);
            inventory.customerReturn(p.getId(), w.getId(), lr.quantity(), "SALES_RETURN", sr.getDocNo());
            ReturnLine line = new ReturnLine();
            line.setProduct(p);
            line.setQuantity(lr.quantity());
            line.setUnitPrice(price);
            line.setTaxPercent(taxPct);
            line.setTaxAmount(calc.tax());
            line.setAmount(calc.total());
            sr.getItems().add(line);
            tax = tax.add(calc.tax());
            total = total.add(calc.total());
        }
        sr.setTaxTotal(Pricing.scale(tax));
        sr.setTotalAmount(Pricing.scale(total));
        returns.save(sr);
        audit.log("SALES_RETURN", "SalesReturn", sr.getDocNo(), r.reason());
        return SalesDtos.toDto(sr);
    }

    @Transactional(readOnly = true)
    public Page<SalesReturnDto> listReturns(Long customerId, Pageable p) {
        Page<SalesReturn> page = customerId == null ? returns.findAll(p) : returns.findByCustomerId(customerId, p);
        return page.map(SalesDtos::toDto);
    }
}
