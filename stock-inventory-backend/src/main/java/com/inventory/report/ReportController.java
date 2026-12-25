package com.inventory.report;

import com.inventory.customer.CustomerRepository;
import com.inventory.order.CustomerOrderRepository;
import com.inventory.product.Product;
import com.inventory.product.ProductRepository;
import com.inventory.sale.Sale;
import com.inventory.sale.SaleRepository;
import jakarta.transaction.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/reports")
public class ReportController {
  private final ProductRepository products;
  private final SaleRepository sales;
  private final CustomerOrderRepository orders;
  private final CustomerRepository customers;

  public ReportController(
    ProductRepository products,
    SaleRepository sales,
    CustomerOrderRepository orders,
    CustomerRepository customers
  ) {
    this.products = products;
    this.sales = sales;
    this.orders = orders;
    this.customers = customers;
  }

  @org.springframework.cache.annotation.Cacheable(value="summary", key="T(com.inventory.security.Workspace).id()")
  @GetMapping("/summary")
  @Transactional
  public Summary summary() {
    List<Product> productList = products.findAll();
    List<Sale> saleList = sales.findAll();
    BigDecimal inventoryValue = productList.stream()
      .map(product -> product.getPrice().multiply(BigDecimal.valueOf(product.getQuantity())))
      .reduce(BigDecimal.ZERO, BigDecimal::add);
    BigDecimal salesRevenue = saleList.stream()
      .map(Sale::getTotalAmount)
      .reduce(BigDecimal.ZERO, BigDecimal::add);
    long lowStockCount = productList.stream()
      .filter(product -> product.getQuantity() <= product.getReorderLevel())
      .count();

    return new Summary(
      productList.size(),
      lowStockCount,
      salesRevenue,
      saleList.size(),
      orders.count(),
      customers.count(),
      inventoryValue
    );
  }

  public record Summary(
    long productCount,
    long lowStockCount,
    BigDecimal salesRevenue,
    long salesCount,
    long orderCount,
    long customerCount,
    BigDecimal inventoryValue
  ) {}
}
