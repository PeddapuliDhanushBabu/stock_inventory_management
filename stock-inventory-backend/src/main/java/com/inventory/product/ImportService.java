package com.inventory.product;

import java.util.*;
import java.io.*;
import java.time.LocalDate;
import java.math.BigDecimal;
import org.apache.commons.csv.*;
import org.apache.poi.ss.usermodel.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import com.inventory.report.StockHistory;

@Service
class ImportService {
  static final List<String> COLUMNS=List.of("sku","name","category","price","unitCost","quantity","reorderLevel","expiryDate");
  private final ProductRepository products;
  private final StockHistory history;
  ImportService(ProductRepository products,StockHistory history){this.products=products;this.history=history;}

  private ResponseStatusException bad(String message){return new ResponseStatusException(HttpStatus.BAD_REQUEST,message);}
  private List<List<String>> read(MultipartFile file) throws IOException {
    List<List<String>> rows=new ArrayList<>();
    try(var stream=file.getInputStream()){
      if(String.valueOf(file.getOriginalFilename()).toLowerCase().endsWith(".csv")){
        try(var csv=CSVFormat.DEFAULT.parse(new InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8))){
          for(var row:csv){if(rows.size()>1000)throw bad("Limit 1,000 items");rows.add(row.toList());}
        }
      }else{
        try(var book=WorkbookFactory.create(stream)){
          var fmt=new DataFormatter(Locale.ROOT);
          for(Row row:book.getSheetAt(0)){
            if(rows.size()>1000)throw bad("Limit 1,000 items");
            var fields=new ArrayList<String>();
            for(int i=0;i<COLUMNS.size();i++){
              Cell c=row.getCell(i);
              if(c!=null&&c.getCellType()==CellType.FORMULA)throw bad("Use values instead of formulas");
              fields.add(c!=null&&c.getCellType()==CellType.NUMERIC&&DateUtil.isCellDateFormatted(c)?
                c.getLocalDateTimeCellValue().toLocalDate().toString():fmt.formatCellValue(c));
            }
            rows.add(fields);
          }
        }
      }
    }
    return rows;
  }
  private BigDecimal amount(String raw){
    BigDecimal value=new BigDecimal(raw);
    if(value.scale()>2||value.signum()<0||value.compareTo(new BigDecimal("999999999999.99"))>0)throw bad("Invalid amount");
    return value;
  }

  @Transactional
  public List<Product> load(MultipartFile file,boolean commit){
    List<List<String>> rows;
    try{rows=read(file);}catch(ResponseStatusException e){throw e;}catch(Exception e){throw bad("Use a CSV or Excel workbook");}
    if(rows.size()<2||!rows.get(0).stream().map(s->s.replace("\uFEFF","").trim()).toList().equals(COLUMNS))
      throw bad("Use the template headers and at least one item");
    var seen=new HashSet<String>();
    var items=new ArrayList<Product>();
    for(int i=1;i<rows.size();i++){
      var r=rows.get(i).stream().map(String::trim).toList();
      if(r.stream().allMatch(String::isEmpty))continue;
      String prefix="Row "+(i+1)+" · ";
      if(r.size()!=8||r.get(0).isBlank()||r.get(1).isBlank()||r.stream().anyMatch(s->s.length()>255))
        throw bad(prefix+"Provide all columns, a SKU and a product name");
      if(!seen.add(r.get(0).toUpperCase(Locale.ROOT))||products.existsBySku(r.get(0)))throw bad(prefix+"Duplicate SKU "+r.get(0));
      try{
        Product p=new Product();
        p.setSku(r.get(0));p.setName(r.get(1));p.setCategory(r.get(2));p.setPrice(amount(r.get(3)));
        if(!r.get(4).isBlank())p.setUnitCost(amount(r.get(4)));
        p.setQuantity(Integer.parseInt(r.get(5)));p.setReorderLevel(Integer.parseInt(r.get(6)));
        if(p.getQuantity()<0||p.getReorderLevel()<0)throw new IllegalArgumentException();
        if(!r.get(7).isBlank())p.setExpiryDate(LocalDate.parse(r.get(7)));
        items.add(p);
      }catch(Exception e){throw bad(prefix+"Check amounts, non-negative whole units and YYYY-MM-DD dates");}
    }
    if(items.isEmpty())throw bad("No items found");
    if(commit)products.saveAll(items).forEach(history::record);
    return items;
  }
}
