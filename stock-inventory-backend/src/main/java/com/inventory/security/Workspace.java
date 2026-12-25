package com.inventory.security;

import com.inventory.user.AppUser;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.boot.autoconfigure.orm.jpa.HibernatePropertiesCustomizer;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import java.util.Map;

@Component
public class Workspace implements CurrentTenantIdentifierResolver<Long>, HibernatePropertiesCustomizer {
  // Zero is reserved for the pre-migration inventory and the synthetic demo.
  private static final ThreadLocal<AppUser> job = new ThreadLocal<>();
  public static void run(AppUser user, Runnable work) {
    job.set(user);
    try { work.run(); } finally { job.remove(); }
  }
  private static JwtAuthenticationToken login() {
    var auth=SecurityContextHolder.getContext().getAuthentication();
    return auth instanceof JwtAuthenticationToken jwt ? jwt : null;
  }
  public static long id() {
    if(job.get()!=null) return job.get().workspace();
    var jwt=login();
    if(jwt==null) return 0L;
    return ((Number)jwt.getToken().getClaim("workspace")).longValue();
  }
  public static String email(String fallback) {
    if(job.get()!=null) return job.get().getEmail();
    var jwt=login();
    return jwt==null ? fallback : jwt.getName();
  }
  public static long preferenceId(){return id()==0?1L:-id();}
  public Long resolveCurrentTenantIdentifier(){return id();}
  public boolean validateExistingCurrentSessions(){return true;}
  public void customize(Map<String,Object> properties){
    properties.put("hibernate.tenant_identifier_resolver",this);
  }
}
