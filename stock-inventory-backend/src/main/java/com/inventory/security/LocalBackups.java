package com.inventory.security;

import java.nio.file.*;
import java.time.LocalDate;
import java.io.IOException;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component @Profile("local")
class LocalBackups {
  private final JdbcTemplate db;
  LocalBackups(JdbcTemplate db){this.db=db;}

  @Scheduled(initialDelay=20000,fixedDelay=3600000)
  void daily() throws IOException {
    String root=System.getenv("LOCALAPPDATA");
    if(root!=null)write(db,Path.of(root,"Stoq","backups"),LocalDate.now());
  }

  static void write(JdbcTemplate db,Path folder,LocalDate date)throws IOException {
    Files.createDirectories(folder);
    var target=folder.resolve("stoq-"+date+".zip");
    if(Files.exists(target))return;
    Path temp=Files.createTempFile(folder,"pending-",".zip");
    try{
      db.execute("BACKUP TO '"+temp.toAbsolutePath().toString().replace("'","''")+"'");
      try(var archive=new java.util.zip.ZipFile(temp.toFile())){
        if(archive.stream().noneMatch(e->e.getName().endsWith(".mv.db")))throw new IOException("Missing database in backup");
      }
      Files.move(temp,target,StandardCopyOption.ATOMIC_MOVE);
    }finally{Files.deleteIfExists(temp);}
    try(var backups=Files.list(folder)){
      var files=backups.filter(p->p.getFileName().toString().matches("stoq-[0-9]{4}-[0-9]{2}-[0-9]{2}\\.zip"))
        .sorted(java.util.Comparator.reverseOrder()).skip(14).toList();
      for(Path file:files)Files.deleteIfExists(file);
    }
  }
}
