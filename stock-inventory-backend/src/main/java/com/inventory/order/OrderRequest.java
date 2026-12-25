package com.inventory.order;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record OrderRequest(
  @NotBlank @Size(max = 100) String customerName,
  @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal totalAmount,
  @Pattern(regexp = "Draft|Processing|Paid|Shipped|Completed|Cancelled") @Size(max = 20) String status
) {}
