package com.inventory.report;

import jakarta.persistence.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.inventory.user.UserRepository;
import java.util.Map;
import java.time.YearMonth;

@Entity
class MailPreference {
  @Id public Long id=com.inventory.security.Workspace.preferenceId();
  public boolean monthly=true;
  public boolean alerts=false;
  public java.time.LocalDate lastDigest;
}
interface Preferences extends JpaRepository<MailPreference,Long>{}

@RestController
@RequestMapping("/api/automation")
class AutomationController {
  private final Preferences preferences;
  private final ReportMailer mail;
  private final Deliveries deliveries;
  private final boolean local;
  AutomationController(Preferences preferences,ReportMailer mail,Deliveries deliveries,org.springframework.core.env.Environment environment){
    this.preferences=preferences;this.mail=mail;this.deliveries=deliveries;
    this.local=environment.matchesProfiles("local");
  }
  @GetMapping Map<String,Object> settings(){
    var receipt=deliveries.findFirstByOrderByPeriodDesc();
    return Map.of("config",preferences.findById(com.inventory.security.Workspace.preferenceId()).orElseGet(MailPreference::new),
      "status",mail.status(),"email",mail.address(),"verified",mail.verified(),"connected",mail.configured(),
      "local",local,"lastSent",receipt==null?"No monthly deliveries yet":receipt.month()+" · "+receipt.sentAt.toLocalDate());
  }
  record Update(boolean monthly,boolean alerts){}
  @PutMapping Map<String,Object> save(@RequestBody Update change){
    var config=preferences.findById(com.inventory.security.Workspace.preferenceId()).orElseGet(MailPreference::new);
    config.monthly=change.monthly();
    config.alerts=change.alerts();
    preferences.save(config);
    return settings();
  }
  @PostMapping("/sample")
  Map<String,String> sample(){
    if(!mail.configured()||!mail.verified())throw new ResponseStatusException(HttpStatus.CONFLICT,"Connect and verify your email first.");
    try{mail.sample();return Map.of("message","The mail server accepted your current month’s workbook.");}
    catch(Exception ex){throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Could not deliver the report. Check your connection.");}
  }
}
