package com.inventory.report;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AssistantTest {
  @Test void coverageRequiresHistory(){
    assertNull(PlanningController.coverage(10,6,4));
    assertNull(PlanningController.coverage(10,30,0));
    assertEquals(5L,PlanningController.coverage(20,30,120));
  }
  @Test void offlineSemanticQuestions(){
    var bot=new AssistantController();
    var cases=java.util.Map.of("What if sales drop 20%?","simulation","How long until I run out?","coverage","Which inventory is idle stock?","idle","What should I buy with a limited budget?","budget","Which items need replenishing?","restock",
        "What is the value of all my inventory?","value",
        "What were my earnings after expenses?","profit",
        "Anything nearing its expiration date?","expiry",
        "How many products did I sell last month?","units");
    cases.forEach((question,expected)->{
      var answer=bot.classify(new AssistantController.Question(question));
      assertTrue(answer.engine().startsWith("MiniLM"),question);
      assertEquals(expected,answer.intent(),question);
    });
  }
}
