package com.erp.common;

import com.erp.master.Product;

public final class LineFactory {
    private LineFactory() {}

    public static void apply(PricedLine line, LineRequest r, Product p, boolean sales) {
        line.setProduct(p);
        line.setUnitPrice(r.unitPrice() != null ? r.unitPrice()
                : Pricing.nz(sales ? p.getSellingPrice() : p.getPurchasePrice()));
        line.setDiscountPercent(Pricing.nz(r.discountPercent()));
        line.setTaxPercent(r.taxPercent() != null ? r.taxPercent() : Pricing.nz(p.getTaxPercent()));
        line.recalc(r.quantity());
    }
}
