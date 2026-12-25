package com.inventory.product;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import java.security.Principal;
import static com.inventory.security.Workspace.id;

@RestController
@RequestMapping("/api/warehouses")
class WarehouseController {
  private final JdbcTemplate db;
  private final WarehouseService service;
  WarehouseController(JdbcTemplate db,WarehouseService service){this.db=db;this.service=service;}
  record Location(long id,String label){}
  record Balance(long productId,long warehouseId,int units){}
  record Movement(String sku,String origin,String target,int units,String time){}
  record Create(@NotBlank @Size(max=100) String name){}
  record Transfer(@Positive long productId,@NotNull Long origin,@NotNull Long target,@Positive int units){}
  @GetMapping Map<String,Object> list(){
    var sites=new ArrayList<Location>();
    sites.add(new Location(0,"Main"));
    sites.addAll(db.query("select id,label from warehouse where workspace_id=? order by id",(r,i)->new Location(r.getLong(1),r.getString(2)),id()));
    return Map.of("sites",sites,
      "balances",db.query("select product_id,warehouse_id,units from allocation where units>0 and warehouse_id in (select id from warehouse where workspace_id=?)",(r,i)->new Balance(r.getLong(1),r.getLong(2),r.getInt(3)),id()),
      "moves",db.query("select sku,origin_name,target_name,units,moved_at from transfer_log where workspace_id=? order by id desc limit 100",
        (r,i)->new Movement(r.getString(1),r.getString(2),r.getString(3),r.getInt(4),r.getString(5)),id()));
  }
  @PostMapping Map<String,Object> create(@Valid @RequestBody Create request){
    if(request.name().trim().equalsIgnoreCase("Main"))throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,"Main already exists");
    db.update("insert into warehouse(label,workspace_id) values(?,?)",request.name().trim(),id());
    return list();
  }
  @PostMapping("/transfer") Map<String,Object> transfer(@Valid @RequestBody Transfer t,Principal actor){
    service.transfer(t.productId(),t.origin(),t.target(),t.units(),actor.getName());
    return list();
  }
}
