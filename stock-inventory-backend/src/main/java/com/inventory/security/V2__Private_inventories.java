package com.inventory.security;

import java.sql.*;
import java.util.*;
import org.flywaydb.core.api.migration.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
@org.springframework.context.annotation.Profile("!cloud")
public class V2__Private_inventories extends BaseJavaMigration {
  @Value("${REPORT_ADMIN:}") String previousOwner;

  public void migrate(Context context) throws SQLException {
    Connection db=context.getConnection();
    boolean h2=db.getMetaData().getDatabaseProductName().equals("H2");
    var existing=new HashSet<String>();
    try(var rows=db.getMetaData().getTables(db.getCatalog(),h2?db.getSchema():null,"%",new String[]{"TABLE"})){
      while(rows.next()) existing.add(rows.getString("TABLE_NAME").toLowerCase(Locale.ROOT));
    }
    try(var sql=db.createStatement()){
      if(existing.contains("users")){
        sql.execute("alter table users add column original_inventory boolean");
        try(var link=db.prepareStatement("update users set original_inventory=true where lower(email)=?")){
          link.setString(1,previousOwner.trim().toLowerCase(Locale.ROOT));
          link.executeUpdate();
        }
      }
      for(String table:List.of("products","stock_revision","sales","customers","customer_orders","suppliers",
          "expense","vendor_quote","report_delivery","warehouse","transfer_log")){
        if(!existing.contains(table)) continue;
        sql.execute("alter table "+table+" add column workspace_id bigint default 0 not null");
        sql.execute("create index ix_"+table+"_owner on "+table+"(workspace_id)");
        if(table.equals("products")||table.equals("warehouse")){
          String field=table.equals("products")?"sku":"label";
          String schema=h2?"current_schema()":"database()";
          var unique=new ArrayList<String>();
          try(var rs=sql.executeQuery("select k.constraint_name from information_schema.key_column_usage k "+
              "join information_schema.table_constraints c on c.table_schema=k.table_schema and c.table_name=k.table_name and c.constraint_name=k.constraint_name "+
              "where k.table_schema="+schema+" and lower(k.table_name)='"+table+"' and c.constraint_type='UNIQUE' "+
              "group by k.constraint_name having count(*)=1 and min(lower(k.column_name))='"+field+"'")){
            while(rs.next()) unique.add(rs.getString(1));
          }
          for(String key:unique) sql.execute("alter table "+table+(h2?" drop constraint ":" drop index ")+(h2?sql.enquoteIdentifier(key,true):"`"+key.replace("`","``")+"`"));
          sql.execute("alter table "+table+" add constraint uq_workspace_"+field+" unique(workspace_id,"+field+")");
        }
      }
    }
  }
}
