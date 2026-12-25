package com.inventory.product;

import java.util.*;
import java.time.LocalDateTime;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
public class WarehouseService {
  private final JdbcTemplate db;
  private final ProductRepository products;
  WarehouseService(JdbcTemplate db,ProductRepository products){this.db=db;this.products=products;}

  public void checkMain(Product product,int newTotal){
    long assigned=db.queryForObject("select coalesce(sum(units),0) from allocation where product_id=?",Long.class,product.getId());
    if(newTotal<assigned)throw new ResponseStatusException(HttpStatus.CONFLICT,
        "Not enough units at Main. Transfer stock back from another warehouse first.");
  }

  String label(long id){
    if(id==0)return "Main";
    return db.queryForList("select label from warehouse where id=? and workspace_id=?",String.class,id,com.inventory.security.Workspace.id()).stream().findFirst()
        .orElseThrow(()->new ResponseStatusException(HttpStatus.BAD_REQUEST,"Unknown warehouse"));
  }

  @Transactional
  public void transfer(long productId,long from,long to,int units,String actor){
    if(units<=0||from==to)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose two locations and positive units");
    Product p=products.findByIdForUpdate(productId).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Unknown product"));
    String origin=label(from),target=label(to);
    if(from==0)checkMain(p,p.getQuantity()-units);
    else if(db.update("update allocation set units=units-? where product_id=? and warehouse_id=? and units>=?",units,productId,from,units)==0)
      throw new ResponseStatusException(HttpStatus.CONFLICT,"Insufficient units at origin");
    if(to!=0 && db.update("update allocation set units=units+? where product_id=? and warehouse_id=?",units,productId,to)==0)
      db.update("insert into allocation(product_id,warehouse_id,units) values(?,?,?)",productId,to,units);
    db.update("insert into transfer_log(actor,sku,origin_name,target_name,units,moved_at,workspace_id) values(?,?,?,?,?,?,?)",
      actor,p.getSku(),origin,target,units,LocalDateTime.now(),com.inventory.security.Workspace.id());
  }
}
