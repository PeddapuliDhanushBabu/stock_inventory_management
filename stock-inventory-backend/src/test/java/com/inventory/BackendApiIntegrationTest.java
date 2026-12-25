package com.inventory;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.greaterThan;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
  "app.demo-account=api-integration@example.com", "REPORT_ADMIN=api-integration@example.com", "SMTP_USER=",
  "spring.datasource.url=jdbc:h2:mem:inventory;MODE=MySQL;DB_CLOSE_DELAY=-1",
  "spring.datasource.driver-class-name=org.h2.Driver",
  "spring.datasource.username=sa",
  "spring.datasource.password=",
  "spring.jpa.hibernate.ddl-auto=create-drop",
  "app.jwt.secret=integration-test-only-secret-key-1234567890"
})
@AutoConfigureMockMvc
@org.springframework.transaction.annotation.Transactional
class BackendApiIntegrationTest {
  @Autowired
  private MockMvc mvc;

  @Autowired
  private ObjectMapper objectMapper;

  private String register(String email) throws Exception {
    var response=mvc.perform(post("/api/auth/register").contentType("application/json")
      .content("""
        {"name":"Workspace owner","email":"%s","password":"only-for-fixtures"}
        """.formatted(email))).andExpect(status().isCreated()).andReturn();
    return "Bearer "+objectMapper.readTree(response.getResponse().getContentAsByteArray()).path("accessToken").asText();
  }

  @Test
  @org.springframework.transaction.annotation.Transactional(propagation=org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
  void privateInventories() throws Exception {
    String a=register("first@example.test"), b=register("second@example.test");
    String item="""
      {"name":"Private stock","sku":"SAME-1","price":10,"quantity":5}
      """;
    var res=mvc.perform(post("/api/products").header("Authorization",a).contentType("application/json").content(item))
      .andExpect(status().isCreated()).andReturn();
    long id=objectMapper.readTree(res.getResponse().getContentAsByteArray()).get("id").asLong();
    mvc.perform(post("/api/warehouses").header("Authorization",a).contentType("application/json").content("{\"name\":\"Depot\"}"))
      .andExpect(status().isOk());
    mvc.perform(put("/api/automation").header("Authorization",a).contentType("application/json").content("{\"monthly\":false}"))
      .andExpect(status().isOk());
    mvc.perform(get("/api/reports/summary").header("Authorization",a)).andExpect(jsonPath("$.productCount").value(1));
    mvc.perform(get("/api/reports/summary").header("Authorization",b)).andExpect(jsonPath("$.productCount").value(0));
    for(var route:java.util.List.of("products","history","audit","sales","expenses","customers","orders","suppliers","quotes"))
      mvc.perform(get("/api/"+route).header("Authorization",b)).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
    mvc.perform(get("/api/planning").header("Authorization",a)).andExpect(jsonPath("$.rows.length()").value(1));
    mvc.perform(get("/api/planning").header("Authorization",b)).andExpect(jsonPath("$.rows").isEmpty());
    mvc.perform(get("/api/reports/monthly").header("Authorization",b)).andExpect(jsonPath("$.report.lines").isEmpty());
    mvc.perform(get("/api/warehouses").header("Authorization",b)).andExpect(jsonPath("$.sites.length()").value(1));
    mvc.perform(get("/api/automation").header("Authorization",b)).andExpect(jsonPath("$.email").value("second@example.test"))
      .andExpect(jsonPath("$.config.monthly").value(true));
    mvc.perform(get("/api/products/"+id).header("Authorization",b)).andExpect(status().isNotFound());
    mvc.perform(put("/api/products/"+id).header("Authorization",b).contentType("application/json").content(item)).andExpect(status().isNotFound());
    mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/products/"+id).header("Authorization",b))
      .andExpect(status().isNotFound());
    mvc.perform(post("/api/products").header("Authorization",b).contentType("application/json").content(item))
      .andExpect(status().isCreated());
    mvc.perform(post("/api/warehouses").header("Authorization",b).contentType("application/json").content("{\"name\":\"Depot\"}"))
      .andExpect(status().isOk());
    mvc.perform(get("/api/products").header("Authorization",a)).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].id").value(id));
  }

  @Test void passwordAndRevocation()throws Exception{
    mvc.perform(post("/api/auth/register").contentType("application/json").content("""
      {"name":"Owner","email":"short@example.test","password":"small"}
      """)).andExpect(status().isBadRequest());
    String token=owner();
    mvc.perform(post("/api/account/signout-all").header("Authorization",token)).andExpect(status().isOk());
    mvc.perform(get("/api/products").header("Authorization",token)).andExpect(status().isUnauthorized());
  }

  private String owner() throws Exception {
    var res=mvc.perform(post("/api/auth/register")
      .contentType(MediaType.APPLICATION_JSON).content("""
        {"name":"Owner","email":"api-integration@example.com","password":"correct-horse-battery"}
        """)).andExpect(status().isCreated()).andReturn();
    return "Bearer "+objectMapper.readTree(res.getResponse().getContentAsString()).path("accessToken").asText();
  }

  @Test void canTransferOnlyUnallocatedUnits() throws Exception {
    String auth=owner();
    var response=mvc.perform(post("/api/products").header("Authorization",auth)
      .contentType(MediaType.APPLICATION_JSON).content("""
        {"name":"Location test","sku":"LOCATION-1","price":10,"quantity":5}
        """)).andExpect(status().isCreated()).andReturn();
    long id=objectMapper.readTree(response.getResponse().getContentAsString()).get("id").asLong();
    var created=mvc.perform(post("/api/warehouses").header("Authorization",auth)
      .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Annex\"}")).andExpect(status().isOk()).andReturn();
    long site=objectMapper.readTree(created.getResponse().getContentAsString()).at("/sites/1/id").asLong();
    String transfer="""
        {"productId":%d,"origin":%d,"target":%d,"units":4}
        """;
    mvc.perform(post("/api/warehouses/transfer").header("Authorization",auth)
      .contentType(MediaType.APPLICATION_JSON).content(transfer.formatted(id,0,site)))
      .andExpect(status().isOk()).andExpect(jsonPath("$.balances[0].units").value(4));
    mvc.perform(post("/api/sales").header("Authorization",auth).contentType(MediaType.APPLICATION_JSON)
      .content("{\"productId\":"+id+",\"quantity\":2}")).andExpect(status().isConflict());
    mvc.perform(post("/api/warehouses/transfer").header("Authorization",auth)
      .contentType(MediaType.APPLICATION_JSON).content(transfer.formatted(id,site,0)))
      .andExpect(status().isOk()).andExpect(jsonPath("$.balances").isEmpty());
    mvc.perform(get("/api/products/"+id).header("Authorization",auth)).andExpect(jsonPath("$.quantity").value(5));
    mvc.perform(get("/api/audit").header("Authorization",auth)).andExpect(jsonPath("$[0].actor").value("api-integration@example.com"));
  }

  @Autowired private com.inventory.product.ProductRepository catalog;

  @Test void importValidatesWholeBatchBeforeWriting() throws Exception {
    String auth=owner();
    String csv="sku,name,category,price,unitCost,quantity,reorderLevel,expiryDate\nMUG-1,Mug,Home,90,55,2,1,\n";
    for(String commit:java.util.List.of("false","invalid","true")){
      String raw=csv+(commit.equals("invalid")?"MUG-1,Another,Home,12,8,1,0,\n":"");
      var file=new org.springframework.mock.web.MockMultipartFile("file","data.csv","text/csv",raw.getBytes());
      mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart("/api/import")
        .file(file).param("commit",commit.equals("false")?"false":"true").header("Authorization",auth))
        .andExpect(status().is(commit.equals("invalid")?400:200));
      org.junit.jupiter.api.Assertions.assertEquals(commit.equals("true"),catalog.existsBySku("MUG-1"));
    }
  }

  @Test void xlsxImport() throws Exception {
    String auth=owner();
    try(var book=new org.apache.poi.xssf.usermodel.XSSFWorkbook();var out=new java.io.ByteArrayOutputStream()){
      var sheet=book.createSheet();
      String[] header="sku,name,category,price,unitCost,quantity,reorderLevel,expiryDate".split(",");
      var first=sheet.createRow(0);
      for(int i=0;i<header.length;i++)first.createCell(i).setCellValue(header[i]);
      var row=sheet.createRow(1);
      row.createCell(0).setCellValue("ABC-XL");row.createCell(1).setCellValue("Book");
      row.createCell(3).setCellValue(45);row.createCell(5).setCellValue(20);row.createCell(6).setCellValue(2);
      book.write(out);
      var file=new org.springframework.mock.web.MockMultipartFile("file","data.xlsx","application/octet-stream",out.toByteArray());
      mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart("/api/import")
        .file(file).param("commit","true").header("Authorization",auth)).andExpect(status().isOk())
        .andExpect(jsonPath("$[0].quantity").value(20));
    }
  }

  @Test void interactiveDocsExposeOperations() throws Exception {
    mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
      .andExpect(jsonPath("$.paths['/api/warehouses/transfer']").exists());
  }

  @Test
  void authenticatedInventoryWorkflowsCoverAllApiDomains() throws Exception {
    mvc.perform(get("/api/health"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.status").value("UP"));
    mvc.perform(get("/api/products")).andExpect(status().isUnauthorized());

    MvcResult registration = mvc.perform(post("/api/auth/register")
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
          {"name":"API Integration User","email":"api-integration@example.com","password":"correct-horse-battery"}
          """))
      .andExpect(status().isCreated())
      .andExpect(jsonPath("$.accessToken").isNotEmpty())
      .andExpect(jsonPath("$.user.password").doesNotExist())
      .andReturn();

    JsonNode auth = objectMapper.readTree(registration.getResponse().getContentAsString());
    String bearerToken = "Bearer " + auth.get("accessToken").asText();

    MvcResult productResult = mvc.perform(post("/api/products")
        .header("Authorization", bearerToken)
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
          {"name":"API Test Keyboard","sku":"API-TEST-KEYBOARD","category":"Accessories","price":150.00,"quantity":10,"reorderLevel":2}
          """))
      .andExpect(status().isCreated())
      .andExpect(jsonPath("$.quantity").value(10))
      .andReturn();
    long productId = objectMapper.readTree(productResult.getResponse().getContentAsString()).get("id").asLong();

    mvc.perform(post("/api/sales")
        .header("Authorization", bearerToken)
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
          {"productId":%d,"quantity":3,"note":"integration invoice"}
          """.formatted(productId)))
      .andExpect(status().isCreated())
      .andExpect(jsonPath("$.totalAmount").value(450.0));

    mvc.perform(get("/api/reports/monthly").header("Authorization", bearerToken))
        .andExpect(status().isOk()).andExpect(jsonPath("$.report.month").isString());
    byte[] bytes = mvc.perform(get("/api/reports/monthly/"+java.time.YearMonth.now()+"/stock.xlsx")
        .header("Authorization", bearerToken)).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
    try(var book = new org.apache.poi.xssf.usermodel.XSSFWorkbook(new java.io.ByteArrayInputStream(bytes))) {
      var sheet = book.getSheetAt(0);
      var row = java.util.stream.StreamSupport.stream(sheet.spliterator(),false)
          .filter(r -> "API-TEST-KEYBOARD".equals(r.getCell(0).toString())).findFirst().orElseThrow();
      org.junit.jupiter.api.Assertions.assertEquals(7,row.getCell(2).getNumericCellValue());
      org.junit.jupiter.api.Assertions.assertEquals(1050,row.getCell(4).getNumericCellValue());
      org.junit.jupiter.api.Assertions.assertEquals(450,row.getCell(7).getNumericCellValue());
    }

    mvc.perform(post("/api/customers")
        .header("Authorization", bearerToken)
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
          {"name":"Jordan Lee","email":"jordan@example.com","phone":"+1 555 0100","city":"Austin","status":"Active"}
          """))
      .andExpect(status().isCreated())
      .andExpect(jsonPath("$.id").isNumber());

    mvc.perform(post("/api/suppliers")
        .header("Authorization", bearerToken)
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
          {"name":"Keyboard Supply Co.","contact":"Taylor","email":"supply@example.com","phone":"+1 555 0101","category":"Accessories","city":"Austin"}
          """))
      .andExpect(status().isCreated())
      .andExpect(jsonPath("$.status").value("Active"));

    MvcResult orderResult = mvc.perform(post("/api/orders")
        .header("Authorization", bearerToken)
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
          {"customerName":"Jordan Lee","totalAmount":450.00}
          """))
      .andExpect(status().isCreated())
      .andExpect(jsonPath("$.orderNumber").isNotEmpty())
      .andReturn();

    long orderId = objectMapper.readTree(orderResult.getResponse().getContentAsString()).get("id").asLong();
    mvc.perform(patch("/api/orders/{id}/status", orderId)
        .header("Authorization", bearerToken)
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
          {"status":"Paid"}
          """))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.status").value("Paid"));

    mvc.perform(get("/api/products/{id}", productId)
        .header("Authorization", bearerToken))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.quantity").value(7));

    mvc.perform(get("/api/reports/summary").header("Authorization", bearerToken))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.productCount", greaterThan(0)))
      .andExpect(jsonPath("$.salesCount").value(1))
      .andExpect(jsonPath("$.orderCount").value(1))
      .andExpect(jsonPath("$.customerCount").value(1));

    mvc.perform(post("/api/auth/login")
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
          {"email":"api-integration@example.com","password":"correct-horse-battery"}
          """))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.accessToken").isNotEmpty());
  }

  @Test
  void independentRegistrationAndReturns() throws Exception {
    String admin=owner();
    mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
      .content("""
        {"name":"Other","email":"someone@example.com","password":"correct-horse-battery"}
        """)).andExpect(status().isCreated());
    mvc.perform(get("/api/team").header("Authorization",admin)).andExpect(status().isNotFound());

    mvc.perform(post("/api/auth/email/request").contentType(MediaType.APPLICATION_JSON)
      .content("""
        {"email":"api-integration@example.com","purpose":"VERIFY"}
        """)).andExpect(status().isForbidden());
    mvc.perform(post("/api/auth/email/request").contentType(MediaType.APPLICATION_JSON)
      .header("Authorization",admin).content("""
        {"email":"another@example.com","purpose":"VERIFY"}
        """)).andExpect(status().isForbidden());
    var created=mvc.perform(post("/api/products").header("Authorization",admin)
      .contentType(MediaType.APPLICATION_JSON).content("""
        {"name":"Book","quantity":4,"price":12,"unitCost":7}
        """)).andExpect(status().isCreated()).andExpect(jsonPath("$.sku").isNotEmpty()).andReturn();
    long product=objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();
    var sale=mvc.perform(post("/api/sales").header("Authorization",admin)
      .contentType(MediaType.APPLICATION_JSON).content("""
        {"productId":%d,"quantity":2}
        """.formatted(product))).andExpect(status().isCreated()).andReturn();
    long id=objectMapper.readTree(sale.getResponse().getContentAsString()).get("id").asLong();
    String path="/api/sales/"+id+"/return";
    mvc.perform(post(path).header("Authorization",admin)).andExpect(status().isOk()).andExpect(jsonPath("$.totalAmount").value(-24));
    mvc.perform(post(path).header("Authorization",admin)).andExpect(status().isConflict());
    mvc.perform(get("/api/products/"+product).header("Authorization",admin)).andExpect(jsonPath("$.quantity").value(4));
    mvc.perform(get("/api/reports/accuracy").header("Authorization",admin)).andExpect(status().isOk());
    mvc.perform(get("/api/automation").header("Authorization",admin)).andExpect(status().isOk());
  }

  @Test
  void duplicateProductSkuReturnsConflict() throws Exception {
    MvcResult registration = mvc.perform(post("/api/auth/register")
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
          {"name":"Duplicate Test User","email":"api-integration@example.com","password":"correct-horse-battery"}
          """))
      .andExpect(status().isCreated())
      .andReturn();
    String token = objectMapper.readTree(registration.getResponse().getContentAsString())
      .get("accessToken").asText();
    String product = """
      {"name":"Duplicate SKU Product","sku":"DUPLICATE-SKU","category":"Test","price":10.00,"quantity":1,"reorderLevel":0}
      """;

    mvc.perform(post("/api/products").header("Authorization", "Bearer " + token)
        .contentType(MediaType.APPLICATION_JSON).content(product))
      .andExpect(status().isCreated());
    mvc.perform(post("/api/products").header("Authorization", "Bearer " + token)
        .contentType(MediaType.APPLICATION_JSON).content(product))
      .andExpect(status().isConflict())
      .andExpect(jsonPath("$.message").value("A product with this SKU already exists"));
  }
}
