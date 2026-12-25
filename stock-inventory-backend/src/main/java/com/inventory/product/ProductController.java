package com.inventory.product;

import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.dao.DataIntegrityViolationException;
import java.util.*;

@RestController
@RequestMapping("/api/products")
@CrossOrigin(origins = "http://localhost:5173")
public class ProductController {
  private final WarehouseService warehouses;
  private final ProductRepository repository;
  private final com.inventory.report.StockHistory history;
  public ProductController(ProductRepository repository, com.inventory.report.StockHistory history,WarehouseService warehouses) {
    this.warehouses=warehouses;
    this.repository = repository;
    this.history = history;
  }
  private Product persist(Product product) {
    Product saved = repository.save(product);
    history.record(saved);
    return saved;
  }
  @GetMapping public List<Product> all() { return repository.findAll(); }
  @GetMapping("/{id}") public Product one(@PathVariable Long id) { return find(id); }
  @Transactional @PostMapping @ResponseStatus(HttpStatus.CREATED) public Product create(@Valid @RequestBody Product product) {
    if (product.getSku()!=null && !product.getSku().isBlank() && repository.existsBySku(product.getSku())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "A product with this SKU already exists");
    }
    product.setId(null);
    return persist(product);
  }
  @Transactional @PutMapping("/{id}") public Product update(@PathVariable Long id, @Valid @RequestBody Product request) {
    Product product = findForUpdate(id);
    if (repository.existsBySkuAndIdNot(request.getSku(), id)) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "A product with this SKU already exists");
    }
    if (request.getSku()==null || request.getSku().isBlank())
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "SKU is required when editing");
    product.setUnitCost(request.getUnitCost());
    product.setExpiryDate(request.getExpiryDate());
    product.setName(request.getName());
    product.setSku(request.getSku());
    product.setCategory(request.getCategory());
    product.setPrice(request.getPrice());
    warehouses.checkMain(product,request.getQuantity());
    product.setQuantity(request.getQuantity());
    product.setReorderLevel(request.getReorderLevel());
    return persist(product);
  }
  @PatchMapping("/{id}/stock/in") @Transactional
  public Product stockIn(@PathVariable Long id, @Valid @RequestBody StockAdjustment adjustment) {
    Product product = findForUpdate(id);
    try {
      product.setQuantity(Math.addExact(product.getQuantity(), adjustment.quantity()));
    } catch (ArithmeticException exception) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Stock quantity exceeds the supported range");
    }
    return persist(product);
  }
  @PatchMapping("/{id}/stock/out") @Transactional
  public Product stockOut(@PathVariable Long id, @Valid @RequestBody StockAdjustment adjustment) {
    Product product = findForUpdate(id);
    if (product.getQuantity() < adjustment.quantity()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Insufficient stock");
    }
    warehouses.checkMain(product,product.getQuantity()-adjustment.quantity());
    product.setQuantity(product.getQuantity() - adjustment.quantity());
    return persist(product);
  }
  @Transactional @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@PathVariable Long id) {
    try {
      Product product = findForUpdate(id);
      warehouses.checkMain(product,0);
      history.remove(product);
      repository.delete(product);
      repository.flush();
    } catch (DataIntegrityViolationException exception) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "A product referenced by a sale cannot be deleted");
    }
  }
  private Product find(Long id) { return repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found")); }
  private Product findForUpdate(Long id) { return repository.findByIdForUpdate(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found")); }
}
