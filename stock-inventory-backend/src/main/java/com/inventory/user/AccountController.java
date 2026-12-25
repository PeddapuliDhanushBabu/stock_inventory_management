package com.inventory.user;

import com.inventory.report.ReportMailer;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.*;
import java.security.SecureRandom;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.scheduling.annotation.Scheduled;

@RestController
@RequestMapping("/api/auth/email")
class AccountController {
  enum Purpose { VERIFY, RESET, SIGNUP }
  record Request(@Email @NotBlank String email,@NotNull Purpose purpose){}
  record Confirmation(@Email @NotBlank String email,@NotNull Purpose purpose,
      @NotBlank @Size(max=40) String code,@Size(min=12,max=64) String password){}
  record Challenge(String hash, Instant issued){}
  private final Map<String,Challenge> codes=new ConcurrentHashMap<>();
  private final SecureRandom random=new SecureRandom();
  private final UserRepository users;
  private final ReportMailer mail;
  private final PasswordEncoder encoder;
  AccountController(UserRepository users,ReportMailer mail,PasswordEncoder encoder){
    this.users=users;this.mail=mail;this.encoder=encoder;
  }

  @Scheduled(fixedDelay=60000) void expire(){
    codes.values().removeIf(c->c.issued().plusSeconds(900).isBefore(Instant.now()));
  }

  @PostMapping("/request")
  Map<String,String> request(@RequestBody @Valid Request body,java.security.Principal principal){

    String email=body.email().toLowerCase(Locale.ROOT);
    if(body.purpose()==Purpose.VERIFY&&(principal==null||!principal.getName().equalsIgnoreCase(email)))
      throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Sign in to confirm your email");
    String key=body.purpose()+email;
    var result=Map.of("message","If the account exists, check your inbox for a code. Codes expire in 15 minutes.");
    if(!mail.configured(email)&&!mail.enrollmentEnabled())throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Email is disconnected. Connect a sender in Settings or use Start-With-Mail.ps1.");
    var user=users.findByEmail(email);
    if(body.purpose()==Purpose.SIGNUP){
      if(!mail.enrollmentEnabled()||user.isPresent())return result;
    }else if(user.isEmpty())return result;
    byte[] bytes=new byte[12];
    random.nextBytes(bytes);
    String code=HexFormat.of().formatHex(bytes);
    var next=new Challenge(encoder.encode(code),Instant.now());
    if(codes.compute(key,(k,c)->c!=null&&c.issued().plusSeconds(60).isAfter(Instant.now())?c:next)!=next)return result;
    try{mail.sendAccountCode(email,code,body.purpose()==Purpose.RESET);}
    catch(org.springframework.mail.MailException e){
      codes.remove(key,next);
      throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Email delivery failed. Check sender settings.");
    }
    return result;
  }

  @GetMapping("/policy") Map<String,Boolean> policy(){return Map.of("verifyOnSignup",mail.enrollmentEnabled());}

  boolean verifySignup(String email,String code){
    if(!mail.enrollmentEnabled())return false;
    String key=Purpose.SIGNUP+email;
    var challenge=codes.get(key);
    if(code==null || challenge==null || challenge.issued().plusSeconds(900).isBefore(Instant.now()) ||
       !encoder.matches(code.trim(),challenge.hash()) || !codes.remove(key,challenge))
       throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Request a fresh email code or check the one you entered.");
    return true;
  }

  static void validatePassword(String password){
    if(password==null||password.isBlank()||password.length()<12||password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>72)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Use 12 to 64 characters, up to 72 UTF-8 bytes.");
  }

  @PostMapping("/confirm")
  @org.springframework.transaction.annotation.Transactional
  Map<String,String> confirm(@RequestBody @Valid Confirmation body,java.security.Principal principal){
    String email=body.email().toLowerCase(Locale.ROOT);
    if(body.purpose()==Purpose.VERIFY&&(principal==null||!principal.getName().equalsIgnoreCase(email)))
      throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Sign in to confirm your email");
    if(body.purpose()==Purpose.SIGNUP)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Confirm during registration");
    if(body.purpose()==Purpose.RESET)validatePassword(body.password());
    var key=body.purpose()+email;
    var challenge=codes.get(key);
    if(body.purpose()==Purpose.RESET&&(body.password()==null||body.password().isBlank()))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Enter a new password");
    if(challenge==null||challenge.issued().plusSeconds(900).isBefore(Instant.now())||
       !encoder.matches(body.code().trim(),challenge.hash())||!codes.remove(key,challenge))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid or expired code");
    var user=users.findByEmail(email).orElseThrow();
    user.verifyEmail();
    if(body.purpose()==Purpose.RESET){
      user.setPassword(encoder.encode(body.password()));
      user.revoke();
    }
    return Map.of("message",body.purpose()==Purpose.RESET?"Password changed. Sign in again.":"Email verified.");
  }
}
