package com.inventory.order;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record OrderStatusRequest(
  @NotBlank
  @Pattern(regexp = "Draft|Processing|Paid|Shipped|Completed|Cancelled")
  String status
) {}
