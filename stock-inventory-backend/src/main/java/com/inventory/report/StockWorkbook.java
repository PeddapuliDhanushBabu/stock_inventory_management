package com.inventory.report;

import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import java.io.*;

class StockWorkbook {
  static byte[] export(MonthlyReport.Sheet report) throws IOException {
    try (var book = new XSSFWorkbook(); var out = new ByteArrayOutputStream()) {
      var sheet = book.createSheet("Stock");
      sheet.createFreezePane(2, 4);
      sheet.setDisplayGridlines(false);
      var band = book.createCellStyle();
      band.setFillForegroundColor(IndexedColors.DARK_TEAL.getIndex());
      band.setFillPattern(FillPatternType.SOLID_FOREGROUND);
      var font = book.createFont();
      font.setBold(true);
      font.setColor(IndexedColors.WHITE.getIndex());
      band.setFont(font);
      var currency = book.createCellStyle();
      currency.setDataFormat(book.createDataFormat().getFormat("#,##0.00"));
      String[] labels = {"SKU","Product","On hand","Price (INR)","Value (INR)","Reorder level","Sold","Revenue (INR)","Demand "+report.target(),"Buy units","Stock status"};
      String[] notes = {
        "STOQ    /    Inventory    •    "+report.month()+"    /    "+(report.month().equals(java.time.YearMonth.now())?"Month to date":"Month end"),
        "Source • Product history and recorded sales. Demand uses a linear trend over up to six completed months. A blank forecast means fewer than three months.",
        "Buy units cover remaining forecast demand plus the reorder level. Without a forecast, only the reorder level applies."
      };
      for (int i=0;i<3;i++) {
        var row = sheet.createRow(i);
        row.setHeightInPoints(24);
        var cell = row.createCell(0);
        cell.setCellValue(notes[i]);
        if(i==0) cell.setCellStyle(band);
        sheet.addMergedRegion(new CellRangeAddress(i,i,0,10));
      }
      var header = sheet.createRow(3);
      header.setHeightInPoints(23);
      for(int i=0;i<labels.length;i++){
        var cell=header.createCell(i);
        cell.setCellValue(labels[i]);
        cell.setCellStyle(band);
        sheet.setColumnWidth(i,256*(i==1?36:i==0?24:20));
      }
      int index=4;
      for(var p : report.lines()){
        var row=sheet.createRow(index++);
        row.createCell(0).setCellValue(p.sku());
        row.createCell(1).setCellValue(p.name());
        row.createCell(2).setCellValue(p.stock());
        row.createCell(3).setCellValue(p.price().doubleValue());
        row.createCell(4).setCellFormula("C"+index+"*D"+index);
        row.createCell(5).setCellValue(p.threshold());
        row.createCell(6).setCellValue(p.sold());
        row.createCell(7).setCellValue(p.revenue().doubleValue());
        if(p.forecast()!=null) row.createCell(8).setCellValue(p.forecast());
        String consumed = report.month().equals(report.target()) ? "G"+index : "0";
        row.createCell(9).setCellFormula("MAX(0,MAX(0,I"+index+"-"+consumed+")+F"+index+"-C"+index+")");
        row.createCell(10).setCellFormula("IF(C"+index+"<=F"+index+",\"Low\",\"Available\")");
        for(int i:new int[]{3,4,7}) row.getCell(i).setCellStyle(currency);
      }
      sheet.setAutoFilter(new CellRangeAddress(3,index-1,0,10));
      var total=sheet.createRow(index);
      total.createCell(0).setCellValue("Total");
      for(int i:new int[]{2,4,6,7,9}){
        char col=(char)('A'+i);
        var cell=total.createCell(i);
        if(index>4) cell.setCellFormula("SUM("+col+"5:"+col+index+")");
        else cell.setCellValue(0);
        if(i==4||i==7) cell.setCellStyle(currency);
      }
      book.getCreationHelper().createFormulaEvaluator().evaluateAll();
      book.write(out);
      return out.toByteArray();
    }
  }
}
