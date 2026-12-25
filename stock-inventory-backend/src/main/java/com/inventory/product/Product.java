package com.inventory.product;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

@Entity
@Table(name = "products", uniqueConstraints=@UniqueConstraint(name="uq_workspace_sku",columnNames={"workspace_id","sku"}))
public class Product extends com.inventory.security.Owned {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
  @DecimalMin("0.0") @Digits(integer=12,fraction=2) private BigDecimal unitCost;
  private java.time.LocalDate expiryDate;
  public BigDecimal getUnitCost(){return unitCost;}
  public void setUnitCost(BigDecimal cost){unitCost=cost;}
  public java.time.LocalDate getExpiryDate(){return expiryDate;}
  public void setExpiryDate(java.time.LocalDate date){expiryDate=date;}
  @NotBlank private String name;
  private String sku;
  @PrePersist void generateSku() {
    if (sku==null || sku.isBlank()) sku="SKU-"+java.util.UUID.randomUUID().toString().substring(0,12).toUpperCase();
  }
  private String category;
  @NotNull @DecimalMin("0.0") private BigDecimal price;
  @NotNull @Min(0) private Integer quantity = 0;
  @NotNull @Min(0) private Integer reorderLevel = 5;
  public Long getId() { return id; } public void setId(Long id) { this.id = id; }
  public String getName() { return name; } public void setName(String name) { this.name = name; }
  public String getSku() { return sku; } public void setSku(String sku) { this.sku = sku; }
  public String getCategory() { return category; } public void setCategory(String category) { this.category = category; }
  public BigDecimal getPrice() { return price; } public void setPrice(BigDecimal price) { this.price = price; }
  public Integer getQuantity() { return quantity; } public void setQuantity(Integer quantity) { this.quantity = quantity; }
  public Integer getReorderLevel() { return reorderLevel; } public void setReorderLevel(Integer reorderLevel) { this.reorderLevel = reorderLevel; }
}
