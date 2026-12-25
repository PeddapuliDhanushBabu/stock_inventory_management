package com.inventory.report;

import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReportingTest {
  @Test void deterministicForest(){
    assertNull(Forest.forecast(new long[]{2,3,4}));
    assertEquals(7L,Forest.forecast(new long[]{7,7,7,7,7,7,7,7}));
    long[] demand={3,8,6,7,2,6,7,10,11,8};
    assertEquals(Forest.forecast(demand),Forest.forecast(demand));
  }

  @Test void attachmentReachesIsolatedMailbox() throws Exception {
    var setup=new com.icegreen.greenmail.util.ServerSetup(0,"127.0.0.1","smtp");
    var server=new com.icegreen.greenmail.util.GreenMail(setup);
    server.start();
    try{
      server.setUser("sender@example.test","sender@example.test","only-in-test");
      var service=new ReportMailer(null,null,"owner@example.test","127.0.0.1",server.getSmtp().getPort(),"sender@example.test","only-in-test");
      var sender=(org.springframework.mail.javamail.JavaMailSenderImpl)org.springframework.test.util.ReflectionTestUtils.getField(service,"sender");
      // Plain SMTP is confined to this temporary loopback test server.
      sender.getJavaMailProperties().setProperty("mail.smtp.starttls.enable","false");
      sender.getJavaMailProperties().setProperty("mail.smtp.starttls.required","false");
      var month=YearMonth.of(2025,11);
      byte[] workbook=StockWorkbook.export(new MonthlyReport.Sheet(month,month.plusMonths(1),List.of()));
      service.deliver(month,workbook);
      assertTrue(server.waitForIncomingEmail(4000,1));
      var message=server.getReceivedMessages()[0];
      assertEquals("owner@example.test",message.getAllRecipients()[0].toString());
      var body=(jakarta.mail.Multipart)message.getContent();
      assertEquals("stock-2025-11.xlsx",body.getBodyPart(1).getFileName());
      assertArrayEquals(workbook,body.getBodyPart(1).getInputStream().readAllBytes());
    }finally{server.stop();}
  }

  @Test void regression() {
    assertNull(DemandModel.predict(new long[]{5,6}));
    assertEquals(11L,DemandModel.predict(new long[]{5,7,9}));
    assertEquals(0L,DemandModel.predict(new long[]{10,5,0}));
  }

  @Test void retryAndDeduplicate() throws Exception {
    var reports=mock(MonthlyReport.class);
    var deliveries=mock(Deliveries.class);
    var month=YearMonth.of(2025,12);
    var due=LocalDateTime.of(2026,1,1,8,0);
    when(reports.firstMonth()).thenReturn(month);
    when(reports.build(month)).thenReturn(new MonthlyReport.Sheet(month,month.plusMonths(1),List.of()));
    var mail=spy(new ReportMailer(reports,deliveries,"admin@example.org","localhost",587,"user","test"));
    doThrow(new java.io.IOException()).doNothing().when(mail).deliver(eq(month),any());
    mail.checkAt(due.minusMinutes(1));
    verify(mail,never()).deliver(any(),any());
    mail.checkAt(due);
    verify(deliveries,never()).saveAndFlush(any());
    mail.checkAt(due.plusHours(1));
    verify(deliveries).saveAndFlush(any());
    when(deliveries.findFirstByOrderByPeriodDesc()).thenReturn(new ReportDelivery(month.toString()));
    mail.checkAt(due.plusDays(1));
    verify(mail,times(2)).deliver(eq(month),any());
  }
}
