package com.erp.master;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SupplierRepository extends JpaRepository<Supplier, Long> {
    long countByActiveTrue();
    List<Supplier> findByActiveTrueOrderByName();
}
