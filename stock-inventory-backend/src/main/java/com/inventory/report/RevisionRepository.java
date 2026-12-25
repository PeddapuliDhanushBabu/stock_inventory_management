package com.inventory.report;

import org.springframework.data.jpa.repository.*;
import java.time.LocalDateTime;
import java.util.List;

interface RevisionRepository extends JpaRepository<StockRevision,Long> {
  List<StockRevision> findAllByOrderByIdDesc();
  boolean existsByProductId(Long id);
  @Query("""
    select r from StockRevision r where r.id in
    (select max(s.id) from StockRevision s where s.recordedAt < :cutoff group by s.productId)
    and r.removed = false order by r.sku
    """)
  List<StockRevision> closing(LocalDateTime cutoff);
  StockRevision findFirstByOrderByIdAsc();
}
