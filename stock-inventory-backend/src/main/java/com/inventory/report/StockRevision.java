package com.inventory.report;

import com.inventory.product.Product;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
class StockRevision extends com.inventory.security.Owned {
  @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
  Long productId;
  String sku, name;
  BigDecimal price;
  int quantity, threshold;
  boolean removed;
  LocalDateTime recordedAt;

  protected StockRevision() {}
  StockRevision(Product p, boolean removed) {
    productId = p.getId();
    sku = p.getSku();
    name = p.getName();
    price = p.getPrice();
    quantity = p.getQuantity();
    threshold = p.getReorderLevel();
    this.removed = removed;
    recordedAt = LocalDateTime.now();
  }
}
