package com.erp.master;

import com.erp.common.NotFoundException;
import com.erp.security.Perm;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/master/products")
@RequiredArgsConstructor
@Transactional
public class ProductController {
    private final ProductRepository products;
    private final CategoryRepository categories;
    private final BrandRepository brands;
    private final UnitRepository units;

    public record ProductRequest(@NotBlank String code, @NotBlank String name, Long categoryId, Long brandId, Long unitId,
                                 String barcode, String description,
                                 @DecimalMin("0.0") BigDecimal purchasePrice, @DecimalMin("0.0") BigDecimal sellingPrice,
                                 @DecimalMin("0.0") @DecimalMax("100.0") BigDecimal taxPercent,
                                 @Min(0) int minStockLevel, @Min(0) int reorderLevel) {}

    @GetMapping
    @Transactional(readOnly = true)
    public Page<Product> list(@RequestParam(required = false) String q, Pageable pageable) {
        return (q == null || q.isBlank()) ? products.findAll(pageable) : products.search(q.trim(), pageable);
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public Product get(@PathVariable Long id) {
        return products.findById(id).orElseThrow(() -> new NotFoundException("Product", id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Perm.AdminOnly
    public Product create(@Valid @RequestBody ProductRequest r) {
        Product p = new Product();
        apply(p, r);
        return products.save(p);
    }

    @PutMapping("/{id}")
    @Perm.AdminOnly
    public Product update(@PathVariable Long id, @Valid @RequestBody ProductRequest r) {
        Product p = products.findById(id).orElseThrow(() -> new NotFoundException("Product", id));
        apply(p, r);
        return p;
    }

    @DeleteMapping("/{id}")
    @Perm.AdminOnly
    public void deactivate(@PathVariable Long id) {
        products.findById(id).orElseThrow(() -> new NotFoundException("Product", id)).setActive(false);
    }

    private void apply(Product p, ProductRequest r) {
        p.setCode(r.code());
        p.setName(r.name());
        p.setCategory(r.categoryId() == null ? null : categories.findById(r.categoryId())
                .orElseThrow(() -> new NotFoundException("Category", r.categoryId())));
        p.setBrand(r.brandId() == null ? null : brands.findById(r.brandId())
                .orElseThrow(() -> new NotFoundException("Brand", r.brandId())));
        p.setUnit(r.unitId() == null ? null : units.findById(r.unitId())
                .orElseThrow(() -> new NotFoundException("Unit", r.unitId())));
        p.setBarcode(r.barcode() == null || r.barcode().isBlank() ? null : r.barcode());
        p.setDescription(r.description());
        p.setPurchasePrice(r.purchasePrice() == null ? BigDecimal.ZERO : r.purchasePrice());
        p.setSellingPrice(r.sellingPrice() == null ? BigDecimal.ZERO : r.sellingPrice());
        p.setTaxPercent(r.taxPercent() == null ? BigDecimal.ZERO : r.taxPercent());
        p.setMinStockLevel(r.minStockLevel());
        p.setReorderLevel(r.reorderLevel());
    }
}
