package com.inventory.supplier;

import com.inventory.product.ProductRepository;
import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@Entity
class VendorQuote extends com.inventory.security.Owned {
  @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
  @NotNull public Long productId;
  @NotNull public Long supplierId;
  @NotNull @Positive @Digits(integer=12,fraction=2) public BigDecimal cost;
  @NotNull public LocalDate dueDate;
  public LocalDate delivered;
}
interface Quotes extends com.inventory.security.OwnedRepository<VendorQuote>{}

@RestController
@RequestMapping("/api/quotes")
class ProcurementController {
  private final Quotes quotes;
  private final SupplierRepository vendors;
  private final ProductRepository products;

  ProcurementController(Quotes quotes,SupplierRepository vendors,ProductRepository products){
    this.quotes=quotes; this.vendors=vendors; this.products=products;
  }
  @GetMapping List<VendorQuote> all(){return quotes.findAll();}
  @PostMapping VendorQuote add(@RequestBody @Valid VendorQuote quote){
    if(!vendors.existsById(quote.supplierId)||!products.existsById(quote.productId))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose an existing product and supplier");
    quote.id=null;
    return quotes.save(quote);
  }
  @PatchMapping("/{id}") VendorQuote received(@PathVariable Long id){
    var quote=quotes.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
    if(quote.delivered!=null) throw new ResponseStatusException(HttpStatus.CONFLICT,"Already delivered");
    quote.delivered=LocalDate.now();
    return quotes.save(quote);
  }
}
