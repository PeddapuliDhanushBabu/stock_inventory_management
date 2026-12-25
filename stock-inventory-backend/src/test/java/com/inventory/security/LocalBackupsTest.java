package com.inventory.security;

import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import static org.junit.jupiter.api.Assertions.*;

class LocalBackupsTest {
  @Test void roundTrip(@TempDir Path folder)throws Exception {
    var date=java.time.LocalDate.now();
    var db=new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:file:"+folder.resolve("inventory"),"sa",""));
    db.execute("create table test_stock(units int)");
    db.update("insert into test_stock values(17)");
    LocalBackups.write(db,folder,date);
    db.update("update test_stock set units=4");
    LocalBackups.write(db,folder,date);
    try(var zip=new java.util.zip.ZipFile(folder.resolve("stoq-"+date+".zip").toFile());
        var in=zip.getInputStream(zip.getEntry("inventory.mv.db"))){
      Files.copy(in,folder.resolve("copy.mv.db"));
    }
    var restored=new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:file:"+folder.resolve("copy")+";IFEXISTS=TRUE","sa",""));
    assertEquals(17,restored.queryForObject("select units from test_stock",Integer.class));
    assertEquals(4,db.queryForObject("select units from test_stock",Integer.class));
  }
}
