package com.inventory;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@org.springframework.scheduling.annotation.EnableScheduling
@SpringBootApplication
public class InventoryApplication {
  public static void main(String[] args) { SpringApplication.run(InventoryApplication.class, args); }
}
