package com.inventory.order;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class CustomerOrderController {
  private final CustomerOrderRepository orders;

  public CustomerOrderController(CustomerOrderRepository orders) {
    this.orders = orders;
  }

  @GetMapping
  public List<CustomerOrder> all() {
    return orders.findAllByOrderByPlacedAtDesc();
  }

  @GetMapping("/{id}")
  public CustomerOrder one(@PathVariable Long id) {
    return find(id);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public CustomerOrder create(@Valid @RequestBody OrderRequest request) {
    CustomerOrder order = new CustomerOrder();
    order.setCustomerName(request.customerName().trim());
    order.setTotalAmount(request.totalAmount());
    order.setStatus(request.status() == null ? "Draft" : request.status());
    return orders.save(order);
  }

  @PatchMapping("/{id}/status")
  public CustomerOrder updateStatus(@PathVariable Long id, @Valid @RequestBody OrderStatusRequest request) {
    CustomerOrder order = find(id);
    order.setStatus(request.status());
    return orders.save(order);
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable Long id) {
    orders.delete(find(id));
  }

  private CustomerOrder find(Long id) {
    return orders.findById(id)
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
  }
}
