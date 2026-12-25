package com.inventory.user;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
public record RegisterRequest(@NotBlank @Size(max = 80) String name, @NotBlank @Email String email, @NotBlank @Size(min = 12, max = 64) String password, @Size(max=40) String code) {}
