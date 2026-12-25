package com.inventory.order;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "customer_orders")
public class CustomerOrder extends com.inventory.security.Owned {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, unique = true, length = 40)
  private String orderNumber;

  @Column(nullable = false, length = 100)
  private String customerName;

  @Column(nullable = false, precision = 12, scale = 2)
  private BigDecimal totalAmount;

  @Column(nullable = false, length = 20)
  private String status = "Draft";

  @Column(nullable = false, updatable = false)
  private LocalDateTime placedAt;

  @PrePersist
  void initialize() {
    if (orderNumber == null) {
      orderNumber = "ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
    if (placedAt == null) {
      placedAt = LocalDateTime.now();
    }
  }

  public Long getId() { return id; }
  public String getOrderNumber() { return orderNumber; }
  public String getCustomerName() { return customerName; }
  public void setCustomerName(String customerName) { this.customerName = customerName; }
  public BigDecimal getTotalAmount() { return totalAmount; }
  public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
  public String getStatus() { return status; }
  public void setStatus(String status) { this.status = status; }
  public LocalDateTime getPlacedAt() { return placedAt; }
}
