package com.erp.security;

import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.annotation.*;

/**
 * Role based permissions as reusable annotations (method-level security).
 * GET endpoints are open to every authenticated role (VIEWER = read only);
 * write endpoints use these annotations.
 */
public final class Perm {
    private Perm() {}

    @Target({ElementType.METHOD, ElementType.TYPE}) @Retention(RetentionPolicy.RUNTIME)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public @interface AdminOnly {}

    @Target({ElementType.METHOD, ElementType.TYPE}) @Retention(RetentionPolicy.RUNTIME)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','PURCHASE_MANAGER','PURCHASE_STAFF')")
    public @interface PurchaseOps {}

    @Target({ElementType.METHOD, ElementType.TYPE}) @Retention(RetentionPolicy.RUNTIME)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','PURCHASE_MANAGER')")
    public @interface PurchaseApprove {}

    @Target({ElementType.METHOD, ElementType.TYPE}) @Retention(RetentionPolicy.RUNTIME)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','PURCHASE_MANAGER','PURCHASE_STAFF','INVENTORY_MANAGER')")
    public @interface GoodsReceiving {}

    @Target({ElementType.METHOD, ElementType.TYPE}) @Retention(RetentionPolicy.RUNTIME)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','PURCHASE_MANAGER','PURCHASE_STAFF','ACCOUNTANT')")
    public @interface PurchaseBilling {}

    @Target({ElementType.METHOD, ElementType.TYPE}) @Retention(RetentionPolicy.RUNTIME)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','INVENTORY_MANAGER')")
    public @interface InventoryOps {}

    @Target({ElementType.METHOD, ElementType.TYPE}) @Retention(RetentionPolicy.RUNTIME)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','SALES_MANAGER','SALES_STAFF')")
    public @interface SalesOps {}

    @Target({ElementType.METHOD, ElementType.TYPE}) @Retention(RetentionPolicy.RUNTIME)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','SALES_MANAGER')")
    public @interface SalesApprove {}

    @Target({ElementType.METHOD, ElementType.TYPE}) @Retention(RetentionPolicy.RUNTIME)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','SALES_MANAGER','SALES_STAFF','INVENTORY_MANAGER')")
    public @interface Delivering {}

    @Target({ElementType.METHOD, ElementType.TYPE}) @Retention(RetentionPolicy.RUNTIME)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','SALES_MANAGER','SALES_STAFF','ACCOUNTANT')")
    public @interface SalesBilling {}

    @Target({ElementType.METHOD, ElementType.TYPE}) @Retention(RetentionPolicy.RUNTIME)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','ACCOUNTANT')")
    public @interface Finance {}
}
