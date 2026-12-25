package com.inventory.report;

import com.inventory.product.*;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StockHistory {
  private final RevisionRepository history;
  private final ProductRepository products;

  StockHistory(RevisionRepository history, ProductRepository products) {
    this.history = history;
    this.products = products;
  }

  @EventListener(ApplicationReadyEvent.class)
  @Transactional
  public void baseline() {
    for (Product p : products.findAll()) {
      if (!history.existsByProductId(p.getId())) record(p);
    }
  }

  public void record(Product p) { history.save(new StockRevision(p, false)); }
  public void remove(Product p) { history.save(new StockRevision(p, true)); }
}
