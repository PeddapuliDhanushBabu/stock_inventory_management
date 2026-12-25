package com.inventory.report;

import com.inventory.product.ProductRepository;
import com.inventory.sale.SaleRepository;
import com.inventory.sale.Sale;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.math.BigDecimal;
import java.util.stream.Collectors;

@RestController
@Transactional(readOnly=true)
class PlanningController {
  private final ProductRepository products;
  private final SaleRepository sales;
  private final RevisionRepository history;
  private final MonthlyReport reports;
  PlanningController(ProductRepository products,SaleRepository sales,RevisionRepository history,MonthlyReport reports){
    this.products=products; this.sales=sales; this.history=history; this.reports=reports;
  }
  record Signal(long id,String name,String sku,int stock,int threshold,BigDecimal price,BigDecimal cost,
                int observed,long idle,long units,Long days,LocalDate stockOut,long need,Long forecast,long sold){}
  record Snapshot(LocalDate asOf,List<Signal> rows){}
  @GetMapping("/api/planning")
  Snapshot planning(){
    var today=LocalDate.now();
    var first=new HashMap<Long,LocalDate>();
    for(var r:history.findAllByOrderByIdDesc()) first.put(r.productId,r.recordedAt.toLocalDate());
    var ledger=sales.findAll().stream().collect(Collectors.groupingBy(s->s.getProduct().getId()));
    var lines=reports.build(YearMonth.from(today)).lines().stream()
      .collect(Collectors.toMap(MonthlyReport.Line::sku,line->line));
    var result=new ArrayList<Signal>();
    for(var p:products.findAll()){
      var line=lines.get(p.getSku());
      var start=first.getOrDefault(p.getId(),today);
      LocalDate latest=null;
      long units=0;
      for(var s:ledger.getOrDefault(p.getId(),List.of())){
        var day=s.getSoldAt().toLocalDate();
        if(day.isAfter(today))continue;
        if(day.isBefore(start))start=day;
        if(s.getQuantity()>0&&(latest==null||day.isAfter(latest))) latest=day;
        if(day.isAfter(today.minusDays(30))) units+=s.getQuantity();
      }
      int observed=(int)Math.min(30,1+ChronoUnit.DAYS.between(start,today));
      Long days=p.getQuantity()==0?Long.valueOf(0):coverage(p.getQuantity(),observed,units);
      long need=line==null?Math.max(0,p.getReorderLevel()-p.getQuantity()):line.order();
      result.add(new Signal(p.getId(),p.getName(),p.getSku(),p.getQuantity(),p.getReorderLevel(),p.getPrice(),
        p.getUnitCost(),observed,ChronoUnit.DAYS.between(latest==null?start:latest,today),units,days,
        days==null||days>3650?null:today.plusDays(days),need,line==null?null:line.forecast(),line==null?0:line.sold()));
    }
    return new Snapshot(today,result);
  }
  static Long coverage(int stock,int observed,long units){
    if(units<=0 || observed<7)return null;
    return (long)Math.ceil((double)stock*observed/units);
  }
}
