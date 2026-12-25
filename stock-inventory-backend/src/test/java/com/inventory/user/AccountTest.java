package com.inventory.user;
import com.inventory.report.ReportMailer;
import org.junit.jupiter.api.Test;
import java.util.Optional;
import org.mockito.ArgumentCaptor;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class AccountTest {
  @Test void signUpCodeIsSingleUse(){
    var users=mock(UserRepository.class);
    var mail=mock(ReportMailer.class);
    when(mail.enrollmentEnabled()).thenReturn(true);
    var accounts=new AccountController(users,mail,new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(4));
    String email="enrollment@example.test";
    accounts.request(new AccountController.Request(email,AccountController.Purpose.SIGNUP),null);
    var code=ArgumentCaptor.forClass(String.class);
    verify(mail).sendAccountCode(eq(email),code.capture(),eq(false));
    assertTrue(accounts.verifySignup(email,code.getValue()));
    assertThrows(org.springframework.web.server.ResponseStatusException.class,()->accounts.verifySignup(email,code.getValue()));
  }
  @Test void throttleExpires(){
    var controller=new AuthController(null,null,null);
    for(int i=0;i<8;i++)controller.limit("one",0);
    assertThrows(org.springframework.web.server.ResponseStatusException.class,()->controller.limit("one",59999));
    controller.limit("two",100);
    controller.limit("one",60000);
  }
  @Test void verificationResetAndReplay(){
    var users=mock(UserRepository.class);
    var mail=mock(ReportMailer.class);
    when(mail.configured(anyString())).thenReturn(true);
    var encoder=new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(4);
    var accounts=new AccountController(users,mail,encoder);
    var user=new AppUser();
    String email="test@example.test";
    user.setEmail(email);
    when(users.findByEmail(email)).thenReturn(Optional.of(user));
    for(var purpose:java.util.List.of(AccountController.Purpose.RESET,AccountController.Purpose.VERIFY)){
      accounts.request(new AccountController.Request(email,purpose),()->email);
      var code=ArgumentCaptor.forClass(String.class);
      verify(mail).sendAccountCode(eq(email),code.capture(),eq(purpose==AccountController.Purpose.RESET));
      var request=new AccountController.Confirmation(email,purpose,code.getValue(),"temporary-test-password");
      accounts.confirm(request,()->email);
      assertTrue(user.verified());
      assertThrows(org.springframework.web.server.ResponseStatusException.class,()->accounts.confirm(request,()->email));
    }
    assertTrue(encoder.matches("temporary-test-password",user.getPassword()));
    assertNotEquals("initial",user.epoch());
  }
}
