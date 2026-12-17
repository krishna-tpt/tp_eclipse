package com.erp.master;

import com.erp.common.BusinessException;
import com.erp.common.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Load master records and make sure they exist and are active. */
@Component
@RequiredArgsConstructor
public class MasterLookup {
    private final ProductRepository products;
    private final SupplierRepository suppliers;
    private final CustomerRepository customers;
    private final WarehouseRepository warehouses;

    public Product product(Long id) {
        Product p = products.findById(id).orElseThrow(() -> new NotFoundException("Product", id));
        if (!p.isActive()) throw new BusinessException("Product is inactive: " + p.getCode());
        return p;
    }

    public Supplier supplier(Long id) {
        Supplier s = suppliers.findById(id).orElseThrow(() -> new NotFoundException("Supplier", id));
        if (!s.isActive()) throw new BusinessException("Supplier is inactive: " + s.getCode());
        return s;
    }

    public Customer customer(Long id) {
        Customer c = customers.findById(id).orElseThrow(() -> new NotFoundException("Customer", id));
        if (!c.isActive()) throw new BusinessException("Customer is inactive: " + c.getCode());
        return c;
    }

    public Warehouse warehouse(Long id) {
        Warehouse w = warehouses.findById(id).orElseThrow(() -> new NotFoundException("Warehouse", id));
        if (!w.isActive()) throw new BusinessException("Warehouse is inactive: " + w.getCode());
        return w;
    }
}
