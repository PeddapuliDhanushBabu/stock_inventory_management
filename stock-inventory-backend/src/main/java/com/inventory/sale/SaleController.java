package com.inventory.sale;
import com.inventory.product.Product;
import com.inventory.product.ProductRepository;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
@RestController @RequestMapping("/api/sales")
public class SaleController {
  private final com.inventory.product.WarehouseService warehouses;
  private final SaleRepository sales; private final ProductRepository products;
  private final com.inventory.report.StockHistory history;
  private final com.inventory.customer.CustomerRepository customers;
  public SaleController(SaleRepository sales, ProductRepository products, com.inventory.report.StockHistory history, com.inventory.customer.CustomerRepository customers, com.inventory.product.WarehouseService warehouses){this.warehouses=warehouses;this.customers=customers;this.history=history;this.sales=sales;this.products=products;}
  @GetMapping @Transactional(readOnly = true) public List<SaleView> all(){return sales.findAllByOrderBySoldAtDesc().stream().map(SaleView::from).toList();}
  @PostMapping @ResponseStatus(HttpStatus.CREATED) @Transactional
  public SaleView create(@Valid @RequestBody SaleRequest request) {
    Product product = products.findByIdForUpdate(request.productId())
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
    if (product.getQuantity() < request.quantity()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Insufficient stock for this sale");
    }
    warehouses.checkMain(product,product.getQuantity()-request.quantity());
    product.setQuantity(product.getQuantity() - request.quantity());
    Sale sale = new Sale();
    var customer = request.customerId()==null ? null : customers.findById(request.customerId())
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,"Customer unavailable"));
    sale.snapshot(product.getUnitCost(), request.customerId(), customer==null?null:customer.getName(), product.getName(), null);
    sale.setProduct(product);
    sale.setQuantity(request.quantity());
    sale.setUnitPrice(product.getPrice());
    sale.setTotalAmount(product.getPrice().multiply(BigDecimal.valueOf(request.quantity())));
    sale.setNote(request.note());
    products.save(product);
    history.record(product);
    return SaleView.from(sales.save(sale));
  }
  @PostMapping("/{id}/return") @Transactional
  public SaleView refund(@PathVariable Long id) {
    Sale original = sales.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Sale not found"));
    var product = products.findByIdForUpdate(original.getProduct().getId()).orElseThrow();
    if(original.getReversalOf()!=null || sales.existsByReversalOf(id))
      throw new ResponseStatusException(HttpStatus.CONFLICT,"Sale already reversed or invalid");
    product.setQuantity(Math.addExact(product.getQuantity(),original.getQuantity()));
    var credit = new Sale();
    credit.snapshot(original.getUnitCost(),original.getCustomerId(),original.getCustomerName(),original.getItemName(),id);
    credit.setProduct(product);
    credit.setQuantity(-original.getQuantity());
    credit.setUnitPrice(original.getUnitPrice());
    credit.setTotalAmount(original.getTotalAmount().negate());
    credit.setNote("Return of sale #"+id);
    history.record(product);
    return SaleView.from(sales.save(credit));
  }

  public record SaleView(Long id,Long productId,String productName,Integer quantity,BigDecimal unitPrice,BigDecimal totalAmount,String note,LocalDateTime soldAt, BigDecimal unitCost,Long customerId,String customerName, Long reversalOf){static SaleView from(Sale sale){return new SaleView(sale.getId(),sale.getProduct().getId(),sale.getItemName(),sale.getQuantity(),sale.getUnitPrice(),sale.getTotalAmount(),sale.getNote(),sale.getSoldAt(),sale.getUnitCost(),sale.getCustomerId(),sale.getCustomerName(),sale.getReversalOf());}}
}
