package com.inventory.report;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;

class ConversationTest {
  private final ConversationController chat=new ConversationController(new com.fasterxml.jackson.databind.ObjectMapper());
  private final ConversationController.Prompt prompt=new ConversationController.Prompt(
    "How could I reduce that loss?", "User: Is there a loss? Stoq: The recorded loss is INR 100.",
    "Net sales INR 500. Cost of sold lamps INR 450. Delivery expenses INR 150. Net loss INR 100.");
  @Test void disabledWithoutRuntime(){
    ReflectionTestUtils.setField(chat,"key","");
    assertTrue(chat.chat(prompt).isEmpty());
  }
  @Test @EnabledIfEnvironmentVariable(named="STOQ_CHAT_KEY",matches=".+")
  void localFollowUp(){
    ReflectionTestUtils.setField(chat,"key",System.getenv("STOQ_CHAT_KEY"));
    var answer=chat.chat(prompt).get("reply");
    assertNotNull(answer);
    System.out.println("Synthetic follow-up: "+answer);
    assertFalse(answer.isBlank());
  }
}
