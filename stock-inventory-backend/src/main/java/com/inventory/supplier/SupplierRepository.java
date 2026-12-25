package com.inventory.supplier;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SupplierRepository extends com.inventory.security.OwnedRepository<Supplier> {}
