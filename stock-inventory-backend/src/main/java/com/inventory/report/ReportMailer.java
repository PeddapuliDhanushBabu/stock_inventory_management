package com.inventory.report;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.*;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.slf4j.LoggerFactory;
import java.time.*;
import com.inventory.security.Workspace;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ReportMailer {
  private final MonthlyReport reports;
  private final Deliveries deliveries;
  private volatile JavaMailSenderImpl sender = new JavaMailSenderImpl();
  private final String admin;
  @org.springframework.beans.factory.annotation.Autowired private com.inventory.user.UserRepository users;
  private final ConcurrentHashMap<String,JavaMailSenderImpl> accounts=new ConcurrentHashMap<>();
  private final java.util.Set<String> failures=ConcurrentHashMap.newKeySet();
  String address(){return Workspace.email(admin);}
  private JavaMailSenderImpl forEmail(String email){
    return accounts.getOrDefault(email,email.equals(admin)?sender:null);
  }
  private JavaMailSenderImpl current(){return forEmail(address());}
  boolean verified(){return users.findByEmail(address()).map(com.inventory.user.AppUser::verified).orElse(false);}
  JavaMailSenderImpl gmail(String password){
    var next=new JavaMailSenderImpl();
    next.setHost("smtp.gmail.com");next.setPort(587);next.setUsername(address());next.setPassword(password);
    next.getJavaMailProperties().putAll(sender.getJavaMailProperties());
    return next;
  }
  synchronized void useGmail(String password){if(password.isBlank()) accounts.remove(address()); else accounts.put(address(),gmail(password));}
  synchronized void sample() throws Exception {
    YearMonth current=YearMonth.now();
    deliver(current,StockWorkbook.export(reports.build(current)));
  }

  @org.springframework.beans.factory.annotation.Autowired private Preferences preferences;
  @org.springframework.beans.factory.annotation.Autowired private com.inventory.product.ProductRepository products;

  ReportMailer(MonthlyReport reports, Deliveries deliveries,
      @Value("${REPORT_ADMIN:}") String admin, @Value("${SMTP_HOST:smtp.gmail.com}") String host,
      @Value("${SMTP_PORT:587}") int port, @Value("${SMTP_USER:}") String user,
      @Value("${SMTP_PASSWORD:}") String password) {
    this.reports=reports;
    this.deliveries=deliveries;
    this.admin=admin.trim().toLowerCase(java.util.Locale.ROOT);
    sender.setHost(host);
    sender.setPort(port);
    sender.setUsername(user);
    sender.setPassword(password);
    var props=sender.getJavaMailProperties();
    props.setProperty("mail.smtp.auth","true");
    props.setProperty("mail.smtp.starttls.enable","true");
    props.setProperty("mail.smtp.starttls.required","true");
    props.setProperty("mail.smtp.ssl.checkserveridentity","true");
    for(String key : new String[]{"timeout","connectiontimeout","writetimeout"})
      props.setProperty("mail.smtp."+key,"15000");
  }

  public boolean configured(){return configured(address());}
  public boolean configured(String email){
    var sender=forEmail(email);
    if(sender==null)return false;
    return !sender.getUsername().isBlank() && !sender.getPassword().isBlank();
  }

  @Value("${STOQ_ACCOUNT_MAIL:false}") private boolean useAccountMail;
  public boolean enrollmentEnabled(){
    return useAccountMail && !sender.getUsername().isBlank() && !sender.getPassword().isBlank();
  }
  public synchronized void sendAccountCode(String address,String code,boolean reset){
    var sender=configured(address)?forEmail(address):this.sender;
    var msg=new org.springframework.mail.SimpleMailMessage();
    msg.setFrom(sender.getUsername());
    msg.setTo(address);
    msg.setSubject(reset?"Stoq password reset":"Stoq email confirmation");
    msg.setText("Your single-use "+(reset?"reset":"confirmation")+" code is "+code+
        ". It expires in 15 minutes. Ignore this email if you did not request it.");
    sender.send(msg);
  }

  String status() {
    if(!configured())
      return "Connect email in Settings";
    if(!verified())return "Verify your email in Settings";
    if(preferences!=null && !preferences.findById(Workspace.preferenceId()).orElseGet(MailPreference::new).monthly) return "Monthly email paused";
    return failures.contains(address()) ? "Delivery failed · retry pending" : "Monthly email enabled";
  }

  @Scheduled(initialDelay=30000, fixedDelay=3600000)
  public void check() {
    for(var user:users.findAll()){
      if(!user.verified()||!configured(user.getEmail()))continue;
      try { Workspace.run(user,this::checkAccount); }
      catch(RuntimeException error){
        failures.add(user.getEmail());
        LoggerFactory.getLogger(getClass()).warn("Inventory mail check failed for account {}",user.getId());
      }
    }
  }
  private synchronized void checkAccount() {
    var sender=current();
    if(!configured()) return;
    if(!verified())return;
    var config=preferences.findById(Workspace.preferenceId()).orElseGet(MailPreference::new);
    var now=LocalDateTime.now();
    if(config.monthly) checkAt(now);
    if(config.alerts && now.getHour()>=8 && !now.toLocalDate().equals(config.lastDigest)){
      var lines=products.findAll().stream()
        .filter(p->p.getQuantity()<=p.getReorderLevel() ||
          (p.getExpiryDate()!=null && !p.getExpiryDate().isAfter(now.toLocalDate().plusDays(30))))
        .map(p->p.getSku()+" | "+p.getName()+" | Stock "+p.getQuantity()+" | Reorder "+p.getReorderLevel()+" | Expiry "+(p.getExpiryDate()==null?"unknown":p.getExpiryDate()))
        .toList();
      if(!lines.isEmpty()){
        var digest=new org.springframework.mail.SimpleMailMessage();
        digest.setFrom(sender.getUsername());
        digest.setTo(address());
        digest.setSubject("Stoq | Stock and expiry alerts | "+now.toLocalDate());
        digest.setText(String.join("\n",lines));
        sender.send(digest);
        config.lastDigest=now.toLocalDate();
        preferences.save(config);
      }
    }
  }

  synchronized void checkAt(LocalDateTime now) {
    var last=deliveries.findFirstByOrderByPeriodDesc();
    var month=last==null ? reports.firstMonth() : YearMonth.parse(last.month()).plusMonths(1);
    while(!month.plusMonths(1).atDay(1).atTime(8,0).isAfter(now)) {
      try {
        deliver(month,StockWorkbook.export(reports.build(month)));
        deliveries.saveAndFlush(new ReportDelivery(month.toString()));
        failures.remove(address());
        month=month.plusMonths(1);
      } catch(Exception ex) {
        failures.add(address());
        LoggerFactory.getLogger(getClass()).warn("Report {} failed ({}). Retrying in one hour.",month,ex.getClass().getSimpleName());
        return;
      }
    }
  }

  void deliver(YearMonth month,byte[] file) throws Exception {
    var sender=current();
    var message=sender.createMimeMessage();
    var helper=new MimeMessageHelper(message,true,"UTF-8");
    helper.setFrom(sender.getUsername());
    helper.setTo(address());
    helper.setSubject("Stoq | "+(month.equals(YearMonth.now())?"Stock report preview":"Monthly stock report")+" | "+month);
    helper.setText("Attached is the "+month+" stock report, including sales, stock value and suggested replenishment. Review estimates before ordering.");
    helper.addAttachment("stock-"+month+".xlsx",new ByteArrayResource(file));
    sender.send(message);
  }
}
