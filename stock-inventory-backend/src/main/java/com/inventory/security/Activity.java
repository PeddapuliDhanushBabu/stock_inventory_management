package com.inventory.security;

import com.inventory.user.*;
import java.security.Principal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import jakarta.servlet.http.*;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.*;
import org.springframework.web.servlet.config.annotation.*;
import org.springframework.web.socket.*;
import org.springframework.web.socket.config.annotation.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.beans.factory.annotation.Value;

@RestController
class Activity extends TextWebSocketHandler implements HandlerInterceptor {
  private final JdbcTemplate db;
  private final CacheManager cache;
  private final UserRepository users;
  record Ticket(String actor,String epoch,Instant until){}
  record Event(String actor,String method,String route,int status,String time){}
  private final Map<String,Ticket> tickets=new ConcurrentHashMap<>();
  private final Map<WebSocketSession,Ticket> listeners=new ConcurrentHashMap<>();
  Activity(JdbcTemplate db,CacheManager cache,UserRepository users){this.db=db;this.cache=cache;this.users=users;}

  @GetMapping("/api/audit")
  List<Event> audit(Principal principal){
    return db.query("select actor,verb,route,result_code,recorded_at from stoq_audit where actor=? order by id desc limit 500",
      (r,i)->new Event(r.getString(1),r.getString(2),r.getString(3),r.getInt(4),r.getString(5)),principal.getName());
  }

  @PostMapping("/api/updates/ticket")
  Map<String,String> ticket(Principal principal){
    String key=UUID.randomUUID().toString();
    var u=users.findByEmail(principal.getName()).orElseThrow();
    tickets.put(key,new Ticket(principal.getName(),u.epoch(),Instant.now().plusSeconds(20)));
    return Map.of("ticket",key);
  }

  @Scheduled(fixedDelay=30000)
  void cleanup(){
    tickets.values().removeIf(t->t.until().isBefore(Instant.now()));
    listeners.forEach((s,t)->{if(t.until().isBefore(Instant.now())) closeSession(s);});
  }
  private void closeSession(WebSocketSession s){
    listeners.remove(s);
    try{s.close();}catch(Exception ignored){}
  }
  @Override public void afterConnectionEstablished(WebSocketSession s){
    listeners.put(s,new Ticket("","",Instant.now().plusSeconds(10)));
  }
  @Override protected void handleTextMessage(WebSocketSession s,TextMessage message){
    var t=tickets.remove(message.getPayload());
    if(t==null||t.until().isBefore(Instant.now())){closeSession(s);return;}
    listeners.put(s,new Ticket(t.actor(),t.epoch(),Instant.now().plusSeconds(1800)));
  }
  @Override public void afterConnectionClosed(WebSocketSession s,CloseStatus code){listeners.remove(s);}

  @Override public void afterCompletion(HttpServletRequest req,HttpServletResponse res,Object handler,Exception ex){
    String route=req.getRequestURI();
    if(req.getUserPrincipal()==null||Set.of("GET","OPTIONS","HEAD").contains(req.getMethod())
      ||route.startsWith("/api/auth/")||route.startsWith("/api/updates/")||route.startsWith("/api/assistant"))return;
    if(res.getStatus()/100==2){
      cache.getCache("summary").evict(Workspace.id());
      listeners.forEach((s,t)->{
        if(!t.actor().equals(req.getUserPrincipal().getName()))return;
        if(users.findByEmail(t.actor()).filter(u->u.epoch().equals(t.epoch())).isEmpty()){
          closeSession(s);return;
        }
        try{synchronized(s){s.sendMessage(new TextMessage("changed"));}}catch(Exception e){closeSession(s);}
      });
    }
    db.update("insert into stoq_audit(actor,verb,route,result_code,recorded_at) values(?,?,?,?,?)",
      req.getUserPrincipal().getName(),req.getMethod(),route.substring(0,Math.min(500,route.length())),res.getStatus(),LocalDateTime.now());
  }
}

@Configuration
@EnableWebSocket
class LiveConfiguration implements WebSocketConfigurer,WebMvcConfigurer {
  private final Activity activity;
  @Value("${app.cors.allowed-origins}") String origins;
  LiveConfiguration(Activity activity){this.activity=activity;}
  @Override public void registerWebSocketHandlers(WebSocketHandlerRegistry registry){
    registry.addHandler(activity,"/live").setAllowedOrigins(origins.split("\\s*,\\s*"));
  }
  @Override public void addInterceptors(InterceptorRegistry registry){registry.addInterceptor(activity).addPathPatterns("/api/**");}
}
