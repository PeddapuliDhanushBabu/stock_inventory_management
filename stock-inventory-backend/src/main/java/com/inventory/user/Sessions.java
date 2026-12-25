package com.inventory.user;

import java.security.Principal;
import java.util.Map;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
class Sessions {
  private final UserRepository users;
  Sessions(UserRepository users){this.users=users;}
  @Transactional @PostMapping("/api/account/signout-all")
  Map<String,String> revoke(Principal principal){
    users.findByEmail(principal.getName()).orElseThrow().revoke();
    return Map.of("message","Signed out on all devices");
  }
}
