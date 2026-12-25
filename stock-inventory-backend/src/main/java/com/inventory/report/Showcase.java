package com.inventory.report;

import com.inventory.product.*;
import java.time.*;
import java.math.BigDecimal;
import java.util.Random;
import org.springframework.context.annotation.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Component;

@Component
@Profile("demo")
@Order(100)
class Showcase implements CommandLineRunner {
  private final JdbcTemplate db;
  private final ProductRepository products;
  private final RevisionRepository revisions;
  Showcase(JdbcTemplate db,ProductRepository products,RevisionRepository revisions){
    this.db=db;this.products=products;this.revisions=revisions;
  }
  @Override @Transactional
  public void run(String... args) throws Exception {
    try(var connection=db.getDataSource().getConnection()){
      if(!connection.getMetaData().getURL().startsWith("jdbc:h2:mem:stoqShowcase"))
        throw new IllegalStateException("Showcase requires its own in-memory database");
    }
    Random rng=new Random(321);
    int index=0;
    for(var p:products.findAll()){
      index++;
      p.setUnitCost(p.getPrice().multiply(BigDecimal.valueOf(.58+.03*index)).setScale(2,java.math.RoundingMode.HALF_UP));
      for(int back=18;back>=0;back--){
        var month=YearMonth.now().minusMonths(back);
        int maxDay=back==0?LocalDate.now().getDayOfMonth():month.lengthOfMonth();
        int units=3+index+(18-back)/3+rng.nextInt(5)+(month.getMonthValue()==11?10:0);
        if(back==0) units=Math.max(1,units*maxDay/month.lengthOfMonth());
        int closing=back==0?p.getQuantity():10+rng.nextInt(30);
        var opening=new StockRevision(p,false);
        opening.recordedAt=month.atDay(1).atStartOfDay();
        opening.quantity=closing+units;
        revisions.save(opening);
        int count=Math.min(4,Math.min(maxDay,units));
        for(int j=1;j<=count;j++){
          int sold=units*j/count-units*(j-1)/count;
          var date=month.atDay(Math.max(1,maxDay*j/count)).atTime(0,j);
          db.update("insert into sales(product_id,quantity,unit_price,total_amount,unit_cost,item_name,note,sold_at,workspace_id) values(?,?,?,?,?,?,?,?,0)",
            p.getId(),sold,p.getPrice(),p.getPrice().multiply(BigDecimal.valueOf(sold)),p.getUnitCost(),p.getName(),"Simulated sale",date);
          var revision=new StockRevision(p,false);
          revision.recordedAt=date;
          revision.quantity=closing+units-units*j/count;
          revisions.save(revision);
        }
      }
    }
  }
}
