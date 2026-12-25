package com.inventory.customer;

import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Entity
@Table(name = "customers")
public class Customer extends com.inventory.security.Owned {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @NotBlank
  @Size(max = 80)
  @Column(nullable = false, length = 80)
  private String name;

  @Email
  @Size(max = 160)
  @Column(length = 160)
  private String email;

  @Size(max = 32)
  @Column(length = 32)
  private String phone;

  @Size(max = 80)
  @Column(length = 80)
  private String city;

  @Column(nullable = false, length = 16)
  private String status = "Active";

  public Long getId() { return id; }
  public String getName() { return name; }
  public void setName(String name) { this.name = name; }
  public String getEmail() { return email; }
  public void setEmail(String email) { this.email = email == null ? null : email.trim().toLowerCase(); }
  public String getPhone() { return phone; }
  public void setPhone(String phone) { this.phone = phone; }
  public String getCity() { return city; }
  public void setCity(String city) { this.city = city; }
  public String getStatus() { return status; }
  public void setStatus(String status) { this.status = status; }
}
