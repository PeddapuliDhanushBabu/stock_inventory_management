package com.inventory.supplier;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SupplierRequest(
  @NotBlank @Size(max = 100) String name,
  @Size(max = 80) String contact,
  @Email @Size(max = 160) String email,
  @Size(max = 32) String phone,
  @Size(max = 80) String category,
  @Size(max = 80) String city,
  @Pattern(regexp = "Active|Inactive") String status
) {
  public SupplierRequest {
    email = email == null || email.isBlank() ? null : email.trim();
  }
}
