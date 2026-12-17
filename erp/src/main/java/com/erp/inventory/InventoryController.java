package com.erp.inventory;

import com.erp.inventory.InventoryDtos.*;
import com.erp.security.Perm;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
public class InventoryController {
    private final StockQueryService query;
    private final StockOperationsService ops;

    // -------- stock views
    @GetMapping("/stock")
    public Page<StockRow> stock(@RequestParam(required = false) Long productId,
                                @RequestParam(required = false) Long warehouseId, Pageable pageable) {
        return query.stock(productId, warehouseId, pageable);
    }

    @GetMapping("/stock/product/{productId}")
    public List<StockRow> stockOfProduct(@PathVariable Long productId) {
        return query.stock(productId, null, Pageable.unpaged()).getContent();
    }

    @GetMapping("/ledger")
    public Page<LedgerRow> ledger(@RequestParam(required = false) Long productId,
                                  @RequestParam(required = false) Long warehouseId,
                                  @RequestParam(required = false) MovementType type,
                                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                  Pageable pageable) {
        Pageable p = pageable.getSort().isSorted() ? pageable
                : PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.DESC, "id"));
        return query.ledger(productId, warehouseId, from, to, type, p);
    }

    @GetMapping("/alerts/low-stock")
    public List<AlertRow> lowStock() {
        return query.lowStock();
    }

    @GetMapping("/alerts/out-of-stock")
    public List<AlertRow> outOfStock() {
        return query.outOfStock();
    }

    @GetMapping("/valuation")
    public Valuation valuation() {
        return query.valuation();
    }

    @GetMapping("/batches")
    public List<BatchRow> batches(@RequestParam Long productId) {
        return query.batchesFor(productId);
    }

    @GetMapping("/batches/expiring")
    public List<BatchRow> expiring(@RequestParam(defaultValue = "30") int days) {
        return query.expiringWithin(days);
    }

    // -------- stock documents
    @PostMapping("/adjustments")
    @ResponseStatus(HttpStatus.CREATED)
    @Perm.InventoryOps
    public AdjustmentDto adjust(@Valid @RequestBody AdjustmentRequest r) {
        return ops.adjust(r);
    }

    @PostMapping("/physical-verification")
    @ResponseStatus(HttpStatus.CREATED)
    @Perm.InventoryOps
    public AdjustmentDto physicalCount(@Valid @RequestBody PhysicalCountRequest r) {
        return ops.physicalCount(r);
    }

    @GetMapping("/adjustments")
    public Page<AdjustmentDto> adjustments(Pageable p) {
        return ops.listAdjustments(p);
    }

    @PostMapping("/transfers")
    @ResponseStatus(HttpStatus.CREATED)
    @Perm.InventoryOps
    public TransferDto transfer(@Valid @RequestBody TransferRequest r) {
        return ops.transfer(r);
    }

    @GetMapping("/transfers")
    public Page<TransferDto> transfers(Pageable p) {
        return ops.listTransfers(p);
    }
}
