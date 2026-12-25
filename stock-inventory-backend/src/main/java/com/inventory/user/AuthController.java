package com.inventory.user;

import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
  @org.springframework.beans.factory.annotation.Autowired private AccountController accounts;
  private final UserRepository users;
  private final java.util.Map<String,java.util.ArrayDeque<Long>> attempts=new java.util.HashMap<>();
  synchronized void limit(String key,long now){
    var recent=attempts.computeIfAbsent(key,k->new java.util.ArrayDeque<>());
    while(!recent.isEmpty()&&recent.peekFirst()<=now-60000)recent.removeFirst();
    if(recent.size()>=8)throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Too many attempts. Wait a minute and try again.");
    recent.addLast(now);
  }
  @org.springframework.scheduling.annotation.Scheduled(fixedDelay=60000)
  synchronized void cleanup(){attempts.values().removeIf(q->q.isEmpty()||q.peekLast()<System.currentTimeMillis()-60000);}
  private final PasswordEncoder passwordEncoder;
  private final TokenService tokens;

  public AuthController(UserRepository users, PasswordEncoder passwordEncoder, TokenService tokens) {
    this.users = users;
    this.passwordEncoder = passwordEncoder;
    this.tokens = tokens;
  }

  @org.springframework.beans.factory.annotation.Value("${app.demo-account:}") private String demo;

  @PostMapping("/register") @ResponseStatus(HttpStatus.CREATED)
  public AuthResponse register(@Valid @RequestBody RegisterRequest request) {

    if (users.existsByEmail(request.email().toLowerCase(java.util.Locale.ROOT).trim())) throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists");
    AccountController.validatePassword(request.password());
    AppUser user = new AppUser();
    if(accounts.verifySignup(request.email().trim().toLowerCase(java.util.Locale.ROOT),request.code())) user.verifyEmail();
    if(userEmailMatchesDemo(request.email())) user.useDemoInventory();
    user.setName(request.name().trim());
    user.setEmail(request.email());
    user.setPassword(passwordEncoder.encode(request.password()));
    return tokens.createToken(users.save(user));
  }

  private boolean userEmailMatchesDemo(String email){return demo.equalsIgnoreCase(email.trim());}

  @PostMapping("/login")
  public AuthResponse login(@Valid @RequestBody LoginRequest request) {
    String key=request.email().trim().toLowerCase(java.util.Locale.ROOT);
    limit(key,System.currentTimeMillis());
    AppUser user = users.findByEmail(request.email().toLowerCase(java.util.Locale.ROOT).trim()).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Incorrect email or password"));
    if (!passwordEncoder.matches(request.password(), user.getPassword())) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Incorrect email or password");
    synchronized(this){attempts.remove(key);}
    return tokens.createToken(user);
  }
}
