package com.inventory.report;

import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.YearMonth;
import java.io.IOException;
import java.util.Map;

@RestController
@RequestMapping("/api/reports/monthly")
class MonthlyController {
  private final MonthlyReport reports;
  private final ReportMailer mailer;
  private final Deliveries deliveries;

  MonthlyController(MonthlyReport reports, ReportMailer mailer, Deliveries deliveries) {
    this.reports=reports;
    this.mailer=mailer;
    this.deliveries=deliveries;
  }

  @GetMapping
  Map<String,Object> preview() {
    var last=deliveries.findFirstByOrderByPeriodDesc();
    return Map.of("report",reports.build(YearMonth.now()),"first",reports.firstMonth(),
        "email",mailer.status(),"lastSent",last==null?"None yet":last.month());
  }

  @GetMapping("/{period}/stock.xlsx")
  ResponseEntity<byte[]> download(@PathVariable String period) throws IOException {
    YearMonth month;
    try { month=YearMonth.parse(period); }
    catch(java.time.DateTimeException ex) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid month"); }
    if(month.isBefore(reports.firstMonth()) || month.isAfter(YearMonth.now()))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Month outside tracked history");
    return ResponseEntity.ok().header("Content-Disposition","attachment; filename=stock-"+month+".xlsx")
        .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        .body(StockWorkbook.export(reports.build(month)));
  }
}
