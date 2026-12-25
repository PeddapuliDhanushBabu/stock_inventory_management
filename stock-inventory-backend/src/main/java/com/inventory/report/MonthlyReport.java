package com.inventory.report;

import com.inventory.sale.SaleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@Transactional(readOnly=true)
class MonthlyReport {
  record Line(String sku, String name, int stock, BigDecimal price, int threshold,
              long sold, BigDecimal revenue, Long forecast, long order) {}
  record Sheet(YearMonth month, YearMonth target, List<Line> lines) {}
  private final RevisionRepository revisions;
  private final SaleRepository sales;

  MonthlyReport(RevisionRepository revisions, SaleRepository sales) {
    this.revisions = revisions;
    this.sales = sales;
  }

  YearMonth firstMonth() {
    var first = revisions.findFirstByOrderByIdAsc();
    return first == null ? YearMonth.now() : YearMonth.from(first.recordedAt);
  }

  Sheet build(YearMonth month) {
    var cutoff = month.plusMonths(1).atDay(1).atStartOfDay();
    var target = month.equals(YearMonth.now()) ? month : month.plusMonths(1);
    Map<Long,TreeMap<YearMonth,SaleRepository.Monthly>> history = new HashMap<>();
    for (var sale : sales.monthly(cutoff))
      history.computeIfAbsent(sale.getItem(), id -> new TreeMap<>())
             .put(YearMonth.of(sale.getYr(), sale.getMo()), sale);

    var lines = new ArrayList<Line>();
    for (var p : revisions.closing(cutoff)) {
      var series = history.getOrDefault(p.productId, new TreeMap<>());
      var actual = series.get(month);
      int count = series.isEmpty() ? 0 : (int)Math.min(6, ChronoUnit.MONTHS.between(series.firstKey(), target));
      long[] units = new long[count];
      for (int i = 0; i < count; i++) {
        var observation = series.get(target.minusMonths(count-i));
        if (observation != null) units[i] = observation.getUnits();
      }
      Long forecast = DemandModel.predict(units);
      long remaining = forecast == null ? 0 : Math.max(0, forecast -
          (target.equals(month) && actual != null ? actual.getUnits() : 0));
      long order = Math.max(0, remaining + p.threshold - p.quantity);
      lines.add(new Line(p.sku,p.name,p.quantity,p.price,p.threshold,
          actual == null ? 0 : actual.getUnits(), actual == null ? BigDecimal.ZERO : actual.getRevenue(),forecast,order));
    }
    return new Sheet(month,target,lines);
  }
}
