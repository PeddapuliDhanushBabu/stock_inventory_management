package com.inventory.supplier;

import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/suppliers")
public class SupplierController {
  private final SupplierRepository suppliers;

  public SupplierController(SupplierRepository suppliers) {
    this.suppliers = suppliers;
  }

  @GetMapping
  public List<Supplier> all() {
    return suppliers.findAll(Sort.by("name").ascending());
  }

  @GetMapping("/{id}")
  public Supplier one(@PathVariable Long id) {
    return find(id);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public Supplier create(@Valid @RequestBody SupplierRequest request) {
    Supplier supplier = new Supplier();
    apply(supplier, request);
    return suppliers.save(supplier);
  }

  @PutMapping("/{id}")
  public Supplier update(@PathVariable Long id, @Valid @RequestBody SupplierRequest request) {
    Supplier supplier = find(id);
    apply(supplier, request);
    return suppliers.save(supplier);
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable Long id) {
    suppliers.delete(find(id));
  }

  private Supplier find(Long id) {
    return suppliers.findById(id)
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Supplier not found"));
  }

  private static void apply(Supplier supplier, SupplierRequest request) {
    supplier.setName(request.name().trim());
    supplier.setContact(request.contact());
    supplier.setEmail(request.email());
    supplier.setPhone(request.phone());
    supplier.setCategory(request.category());
    supplier.setCity(request.city());
    supplier.setStatus(request.status() == null ? "Active" : request.status());
  }
}
