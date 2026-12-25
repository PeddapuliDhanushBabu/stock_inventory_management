package com.inventory.report;

import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;
import java.util.List;
import java.math.BigDecimal;

@RestController
class HistoryController {
  private final RevisionRepository revisions;
  HistoryController(RevisionRepository revisions){this.revisions=revisions;}
  record Entry(Long id,Long productId,String sku,String name,int quantity,BigDecimal price,LocalDateTime time,boolean removed){}
  @GetMapping("/api/history")
  List<Entry> history(){
    return revisions.findAllByOrderByIdDesc().stream()
        .map(r->new Entry(r.id,r.productId,r.sku,r.name,r.quantity,r.price,r.recordedAt,r.removed)).toList();
  }
}
