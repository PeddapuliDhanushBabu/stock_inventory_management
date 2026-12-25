package com.inventory.sale;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface SaleRepository extends com.inventory.security.OwnedRepository<Sale> {
  List<Sale> findAllByOrderBySoldAtDesc();
  interface Monthly {
    Long getItem();
    Integer getYr();
    Integer getMo();
    Long getUnits();
    java.math.BigDecimal getRevenue();
  }
  @org.springframework.data.jpa.repository.Query("""
    select s.product.id as item, year(s.soldAt) as yr, month(s.soldAt) as mo,
    sum(s.quantity) as units, sum(s.totalAmount) as revenue from Sale s
    where s.soldAt < :end group by s.product.id, year(s.soldAt), month(s.soldAt)
    """)
  List<Monthly> monthly(java.time.LocalDateTime end);
  boolean existsByReversalOf(Long id);
  boolean existsByProductId(Long productId);
}
