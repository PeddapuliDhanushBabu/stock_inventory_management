package com.inventory.customer;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerRepository extends com.inventory.security.OwnedRepository<Customer> {
  boolean existsByEmail(String email);
  boolean existsByEmailAndIdNot(String email, Long id);
}
