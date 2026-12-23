package com.erp.master;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/master/categories")
class CategoryController extends MasterController<Category> {
	CategoryController(CategoryRepository r) {
		super(r, "Category");
	}
}

@RestController
@RequestMapping("/api/master/brands")
class BrandController extends MasterController<Brand> {
	BrandController(BrandRepository r) {
		super(r, "Brand");
	}
}

@RestController
@RequestMapping("/api/master/units")
class UnitController extends MasterController<Unit> {
	UnitController(UnitRepository r) {
		super(r, "Unit");
	}
}

@RestController
@RequestMapping("/api/master/taxes")
class TaxRateController extends MasterController<TaxRate> {
	TaxRateController(TaxRateRepository r) {
		super(r, "Tax rate");
	}
}

@RestController
@RequestMapping("/api/master/warehouses")
class WarehouseController extends MasterController<Warehouse> {
	WarehouseController(WarehouseRepository r) {
		super(r, "Warehouse");
	}
}

@RestController
@RequestMapping("/api/master/suppliers")
class SupplierController extends MasterController<Supplier> {
	SupplierController(SupplierRepository r) {
		super(r, "Supplier");
	}
}

@RestController
@RequestMapping("/api/master/customers")
class CustomerController extends MasterController<Customer> {
	CustomerController(CustomerRepository r) {
		super(r, "Customer");
	}
}
