package com.inventory.report;

import com.inventory.sale.SaleRepository;
import java.time.YearMonth;
import java.util.*;
import java.time.temporal.ChronoUnit;
import org.springframework.web.bind.annotation.*;

@RestController
class AccuracyController {
  private final SaleRepository sales;
  AccuracyController(SaleRepository sales){this.sales=sales;}

  record Score(long productId, YearMonth month, long predicted, long actual, long baseline,long smoothed, Long forest,long moving) {}

  @GetMapping("/api/reports/accuracy")
  List<Score> evaluate(){
    YearMonth end=YearMonth.now();
    Map<Long,TreeMap<YearMonth,Long>> data=new TreeMap<>();
    for(var row:sales.monthly(end.atDay(1).atStartOfDay()))
      data.computeIfAbsent(row.getItem(),id->new TreeMap<>())
          .put(YearMonth.of(row.getYr(),row.getMo()),row.getUnits());
    var scores=new ArrayList<Score>();
    data.forEach((id,series)->{
      var start=series.firstKey();
      for(var month=start.plusMonths(3);month.isBefore(end);month=month.plusMonths(1)){
        int n=(int)Math.min(6,ChronoUnit.MONTHS.between(start,month));
        long[] training=new long[n];
        for(int i=0;i<n;i++) training[i]=series.getOrDefault(month.minusMonths(n-i),0L);
        int count=(int)Math.min(18,ChronoUnit.MONTHS.between(start,month));
        long[] past=new long[count];
        for(int i=0;i<count;i++)past[i]=series.getOrDefault(month.minusMonths(count-i),0L);
        double level=past[0];
        for(int i=1;i<count;i++)level=0.4*past[i]+0.6*level;
        scores.add(new Score(id,month,DemandModel.predict(training),
            series.getOrDefault(month,0L),training[n-1],Math.max(0,Math.round(level)),Forest.forecast(past),Math.max(0,Math.round(Arrays.stream(training,n-3,n).average().orElseThrow()))));
      }
    });
    return scores;
  }
}
