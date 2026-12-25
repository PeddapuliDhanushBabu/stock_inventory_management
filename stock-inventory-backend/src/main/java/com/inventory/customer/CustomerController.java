package com.inventory.customer;

import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {
  private final CustomerRepository customers;

  public CustomerController(CustomerRepository customers) {
    this.customers = customers;
  }

  @GetMapping
  public List<Customer> all() {
    return customers.findAll(Sort.by("name").ascending());
  }

  @GetMapping("/{id}")
  public Customer one(@PathVariable Long id) {
    return find(id);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public Customer create(@Valid @RequestBody CustomerRequest request) {
    String email = normalizedEmail(request.email());
    if (email != null && customers.existsByEmail(email)) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "A customer with this email already exists");
    }
    Customer customer = new Customer();
    apply(customer, request);
    return customers.save(customer);
  }

  @PutMapping("/{id}")
  public Customer update(@PathVariable Long id, @Valid @RequestBody CustomerRequest request) {
    Customer customer = find(id);
    String email = normalizedEmail(request.email());
    if (email != null && customers.existsByEmailAndIdNot(email, id)) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "A customer with this email already exists");
    }
    apply(customer, request);
    return customers.save(customer);
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable Long id) {
    customers.delete(find(id));
  }

  private Customer find(Long id) {
    return customers.findById(id)
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer not found"));
  }

  private static String normalizedEmail(String email) {
    return email == null || email.isBlank() ? null : email.trim().toLowerCase();
  }

  private static void apply(Customer customer, CustomerRequest request) {
    customer.setName(request.name().trim());
    customer.setEmail(request.email());
    customer.setPhone(request.phone());
    customer.setCity(request.city());
    customer.setStatus(request.status() == null ? "Active" : request.status());
  }
}
