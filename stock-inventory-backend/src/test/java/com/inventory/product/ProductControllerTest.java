package com.inventory.product;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductControllerTest {
  @Mock
  private ProductRepository products;

  @Mock private com.inventory.report.StockHistory history;

  @Mock private WarehouseService warehouses;
  @InjectMocks
  private ProductController controller;

  @Test
  void stockInAddsQuantity() {
    Product product = productWithQuantity(7);
    when(products.findByIdForUpdate(1L)).thenReturn(Optional.of(product));
    when(products.save(product)).thenReturn(product);

    Product updated = controller.stockIn(1L, new StockAdjustment(5, "restock"));

    assertEquals(12, updated.getQuantity());
    verify(products).save(product);
  }

  @Test
  void stockOutRejectsQuantityAboveAvailableStock() {
    Product product = productWithQuantity(2);
    when(products.findByIdForUpdate(1L)).thenReturn(Optional.of(product));

    assertThrows(ResponseStatusException.class,
      () -> controller.stockOut(1L, new StockAdjustment(3, "sale")));

    assertEquals(2, product.getQuantity());
    verify(products, never()).save(product);
  }

  @Test
  void createRejectsDuplicateSku() {
    Product product = productWithQuantity(3);
    product.setSku("SKU-1");
    when(products.existsBySku("SKU-1")).thenReturn(true);

    assertThrows(ResponseStatusException.class, () -> controller.create(product));

    verify(products, never()).save(product);
  }

  private static Product productWithQuantity(int quantity) {
    Product product = new Product();
    product.setId(1L);
    product.setName("Test product");
    product.setSku("SKU-1");
    product.setPrice(new BigDecimal("10.00"));
    product.setQuantity(quantity);
    product.setReorderLevel(1);
    return product;
  }
}
