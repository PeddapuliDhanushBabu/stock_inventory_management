package com.inventory.product;

import java.util.List;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
class ImportController {
  private final ImportService service;
  ImportController(ImportService service){this.service=service;}
  @PostMapping(value="/api/import",consumes="multipart/form-data")
  List<Product> upload(@RequestPart("file") MultipartFile file,@RequestParam(defaultValue="false") boolean commit){
    return service.load(file,commit);
  }
}
