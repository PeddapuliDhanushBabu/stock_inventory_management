package com.inventory.customer;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CustomerRequest(
  @NotBlank @Size(max = 80) String name,
  @Email @Size(max = 160) String email,
  @Size(max = 32) String phone,
  @Size(max = 80) String city,
  @Pattern(regexp = "Active|Inactive") String status
) {
  public CustomerRequest {
    email = email == null || email.isBlank() ? null : email.trim();
  }
}
