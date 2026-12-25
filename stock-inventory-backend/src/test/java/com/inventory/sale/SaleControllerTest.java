package com.inventory.sale;

import com.inventory.product.Product;
import com.inventory.product.ProductRepository;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SaleControllerTest {
  @Mock
  private SaleRepository sales;

  @Mock
  private ProductRepository products;

  @Mock private com.inventory.report.StockHistory history;

  @Mock private com.inventory.product.WarehouseService warehouses;
  @InjectMocks
  private SaleController controller;

  @Test
  void creatingSaleReducesStockAndStoresSaleTotal() {
    Product product = productWithQuantity(8);
    when(products.findByIdForUpdate(1L)).thenReturn(Optional.of(product));
    when(sales.save(any(Sale.class))).thenAnswer(invocation -> invocation.getArgument(0));

    SaleController.SaleView result = controller.create(new SaleRequest(1L, 3, "invoice"));

    assertEquals(5, product.getQuantity());
    assertEquals(new BigDecimal("30.00"), result.totalAmount());
    verify(products).save(product);
    verify(sales).save(any(Sale.class));
  }

  @Test
  void creatingSaleWithInsufficientStockDoesNotPersistSale() {
    Product product = productWithQuantity(1);
    when(products.findByIdForUpdate(1L)).thenReturn(Optional.of(product));

    assertThrows(ResponseStatusException.class,
      () -> controller.create(new SaleRequest(1L, 2, null)));

    assertEquals(1, product.getQuantity());
    verify(sales, never()).save(any(Sale.class));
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
