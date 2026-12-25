package com.inventory.order;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CustomerOrderRepository extends com.inventory.security.OwnedRepository<CustomerOrder> {
  List<CustomerOrder> findAllByOrderByPlacedAtDesc();
  long countByStatus(String status);
}
