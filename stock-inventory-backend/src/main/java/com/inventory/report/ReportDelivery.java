package com.inventory.report;

import jakarta.persistence.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;

@Entity
class ReportDelivery extends com.inventory.security.Owned {
  @Id String period;
  LocalDateTime sentAt;
  String month(){return period.substring(period.lastIndexOf('/')+1);}
  protected ReportDelivery() {}
  ReportDelivery(String period) {
    this.period=com.inventory.security.Workspace.id()==0?period:com.inventory.security.Workspace.id()+"/"+period;
    sentAt=LocalDateTime.now();
  }
}
interface Deliveries extends JpaRepository<ReportDelivery,String> {
  ReportDelivery findFirstByOrderByPeriodDesc();
}
