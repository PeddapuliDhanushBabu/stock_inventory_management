package com.inventory;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.*;
import java.util.*;
import java.time.YearMonth;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

@ActiveProfiles("demo")
@AutoConfigureMockMvc
@SpringBootTest(properties={
  "spring.datasource.url=jdbc:h2:mem:stoqShowcaseBuild;MODE=MySQL;DB_CLOSE_DELAY=-1",
  "app.jwt.secret=integration-only-demo-setup-random-value",
  "app.demo-account=example@example.test","REPORT_ADMIN=example@example.test","SMTP_USER=","SMTP_PASSWORD="
})
class ShowcaseTest {
  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;

  @Test void generateSyntheticPortfolio() throws Exception {
    var registration=mvc.perform(post("/api/auth/register")
      .contentType("application/json").content("""
          {"name":"Sample","email":"example@example.test","password":"test-fixture-only"}
          """)).andExpect(status().isCreated()).andReturn().getResponse();
    var auth="Bearer "+json.readTree(registration.getContentAsByteArray()).path("accessToken").asText();
    var data=json.createObjectNode();
    for(String path:List.of("products","sales","history","expenses","reports/monthly","reports/accuracy","reports/summary","planning")){
      var response=mvc.perform(get("/api/"+path).header("Authorization",auth))
          .andExpect(status().isOk()).andReturn().getResponse();
      data.set(path.substring(path.lastIndexOf('/')+1),json.readTree(response.getContentAsByteArray()));
    }
    assertEquals(8,data.path("products").size());
    assertEquals(120,data.path("accuracy").size());
    assertEquals(8,data.at("/monthly/report/lines").size());
    for(var sale:data.path("sales"))assertEquals("Simulated sale",sale.path("note").asText());
    var bytes=mvc.perform(get("/api/reports/monthly/"+YearMonth.now().minusMonths(1)+"/stock.xlsx")
      .header("Authorization",auth)).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
    data.put("workbook",Base64.getEncoder().encodeToString(bytes));
    Files.writeString(Path.of("target","synthetic-portfolio.json"),json.writeValueAsString(data));
  }
}
