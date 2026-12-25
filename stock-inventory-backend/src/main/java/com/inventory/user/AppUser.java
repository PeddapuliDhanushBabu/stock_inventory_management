package com.inventory.user;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")
public class AppUser {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
  @Column(nullable = false) private String name;
  @Column(nullable = false, unique = true) private String email;
  @Column(nullable = false) private String password;
  @Column(nullable = false, updatable = false) private LocalDateTime createdAt = LocalDateTime.now();
  private String sessionEpoch;
  private Boolean originalInventory;
  public long workspace(){return Boolean.TRUE.equals(originalInventory)?0L:id;}
  void useDemoInventory(){originalInventory=true;}
  private Boolean emailVerified;
  public boolean verified(){return Boolean.TRUE.equals(emailVerified);}
  public String epoch(){return sessionEpoch==null?"initial":sessionEpoch;}
  void verifyEmail(){emailVerified=true;}
  void revoke(){sessionEpoch=java.util.UUID.randomUUID().toString();}
  public Long getId() { return id; } public String getName() { return name; } public void setName(String name) { this.name = name; }
  public String getEmail() { return email; } public void setEmail(String email) { this.email = email.toLowerCase(java.util.Locale.ROOT).trim(); }
  public String getPassword() { return password; } public void setPassword(String password) { this.password = password; }
  public LocalDateTime getCreatedAt() { return createdAt; }
}
