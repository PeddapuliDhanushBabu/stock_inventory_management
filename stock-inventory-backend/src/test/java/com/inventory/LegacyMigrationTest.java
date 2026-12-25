package com.inventory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="STOQ_CHECK_COPY",matches="true")
@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:file:./target/check-workspaces;MODE=MySQL;IFEXISTS=TRUE",
  "spring.datasource.username=sa","spring.datasource.password=","SMTP_USER=","SMTP_PASSWORD=",
  "app.jwt.secret=private-migration-fixture-only-1234567890"})
class LegacyMigrationTest {
  @Autowired JdbcTemplate db;
  @Test void legacyDataRemainsWithOriginalAccount(){
    assertEquals(1,db.queryForObject("select count(*) from users where original_inventory=true",Integer.class));
    assertEquals(0,db.queryForObject("select count(*) from products where workspace_id<>0 or workspace_id is null",Integer.class));
    assertEquals(0,db.queryForObject("select count(*) from sales where workspace_id<>0 or workspace_id is null",Integer.class));
    assertEquals(0,db.queryForObject("select count(*) from information_schema.table_constraints where table_name='PRODUCTS' and constraint_type='UNIQUE' and constraint_name<>'UQ_WORKSPACE_SKU'",Integer.class));
  }
}
