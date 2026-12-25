package com.inventory.report;

import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.web.bind.annotation.*;

@Entity
class Expense extends com.inventory.security.Owned {
  @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
  @NotBlank public String description;
  @NotNull @Positive @Digits(integer=12,fraction=2) public BigDecimal amount;
  @NotNull @PastOrPresent public LocalDate incurred;
}
interface Expenses extends com.inventory.security.OwnedRepository<Expense>{}

@RestController
@RequestMapping("/api/expenses")
class ExpenseController {
  private final Expenses expenses;
  ExpenseController(Expenses expenses){this.expenses=expenses;}
  @GetMapping List<Expense> all(){return expenses.findAll();}
  @PostMapping Expense add(@Valid @RequestBody Expense expense){
    expense.id=null;
    return expenses.save(expense);
  }
}
