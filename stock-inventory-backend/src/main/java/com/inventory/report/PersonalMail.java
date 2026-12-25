package com.inventory.report;

import com.inventory.user.UserRepository;
import com.sun.jna.platform.win32.Crypt32Util;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.*;
import jakarta.annotation.PostConstruct;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@Profile("local")
@RequestMapping("/api/account/gmail")
class PersonalMail {
  private final ReportMailer mail;
  private final UserRepository users;
  PersonalMail(ReportMailer mail, UserRepository users){
    this.mail=mail;
    this.users=users;
  }
  private Path saved(){
    String root=System.getenv("LOCALAPPDATA");
    return root==null||!System.getProperty("os.name").startsWith("Windows")?null:
        Path.of(root,"Stoq","gmail-"+UUID.nameUUIDFromBytes(mail.address().getBytes(StandardCharsets.UTF_8))+".bin");
  }

  @PostConstruct void restore(){
    for(var user:users.findAll()) com.inventory.security.Workspace.run(user,this::restoreAccount);
  }
  private void restoreAccount(){
    Path saved=saved();
    if(saved==null || mail.configured() || !Files.isRegularFile(saved))return;
    try{
      byte[] clear=Crypt32Util.cryptUnprotectData(Files.readAllBytes(saved));
      try{mail.useGmail(new String(clear,StandardCharsets.UTF_8));}
      finally{Arrays.fill(clear,(byte)0);}
    }catch(Exception|LinkageError ex){
      org.slf4j.LoggerFactory.getLogger(getClass()).warn("Reconnect Gmail in Settings to resume reporting.");
    }
  }

  record Connect(String password,boolean remember){}
  @PostMapping
  synchronized Map<String,String> connect(@RequestBody Connect request,Principal principal,HttpServletRequest http){
    Path saved=saved();
    if(!principal.getName().equalsIgnoreCase(mail.address()) || !http.getRemoteAddr().equals("127.0.0.1"))
      throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Connect Gmail from this computer.");
    String password=Objects.toString(request.password(),"").replaceAll("\\s","");
    if(!password.matches("[a-zA-Z0-9]{16}"))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Enter the 16-character Google app password.");
    JavaMailSenderImpl candidate=mail.gmail(password);
    try{candidate.testConnection();}
    catch(jakarta.mail.MessagingException ex){
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Gmail could not connect. Check the app password, account and internet connection.");
    }
    try{
      if(request.remember()){
        if(saved==null)throw new java.io.IOException();
        Files.createDirectories(saved.getParent());
        byte[] clear=password.getBytes(StandardCharsets.UTF_8);
        try{Files.write(saved,Crypt32Util.cryptProtectData(clear));}
        finally{Arrays.fill(clear,(byte)0);}
      }else if(saved!=null)Files.deleteIfExists(saved);
    }catch(Exception|LinkageError e){
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Windows could not save the connection. Try without Remember.");
    }
    mail.useGmail(password);

    return Map.of("message",request.remember()?"Gmail connected and saved for this Windows account.":"Gmail connected until the API restarts.");
  }

  @DeleteMapping
  synchronized Map<String,String> disconnect() throws java.io.IOException {
    Path saved=saved();
    if(saved!=null)Files.deleteIfExists(saved);
    mail.useGmail("");
    return Map.of("message","Saved connection cleared. External SMTP settings are managed at startup.");
  }
}
