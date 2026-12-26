package com.inventory.report;

import dev.langchain4j.model.embedding.onnx.allminilml6v2q.AllMiniLmL6V2QuantizedEmbeddingModel;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.data.embedding.Embedding;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController
class AssistantController {
  private static final Map<String,List<String>> TOPICS=Map.ofEntries(
    Map.entry("coverage",List.of("How many days of stock remain?","When will I run out?","Predict a stockout date")),
    Map.entry("idle",List.of("Capital tied up in dead stock","Which inventory has been idle for sixty days?")),
    Map.entry("budget",List.of("What should I purchase with my limited budget?","Optimize my spending on restocking within budget")),
    Map.entry("simulation",List.of("What if sales volume increases by 20 percent?","Simulate an increase in supplier costs")),
    Map.entry("restock",List.of("Which items should I reorder and how much will it cost?","What should I restock?","What supplies do I need to purchase?","What should I buy to replenish inventory?")),
    Map.entry("low",List.of("Which products are running low?","What is out of stock?","Which items are almost gone?","Stock shortage below reorder threshold")),
    Map.entry("expiry",List.of("What is going to expire soon?","Are any products past their use by date?","Show expired items")),
    Map.entry("best",List.of("What product made the most money?","Best selling product by revenue","Top revenue generator last month")),
    Map.entry("profit",List.of("How much profit did I make?","What are my earnings after costs and expenses?","Did I make a loss?")),
    Map.entry("revenue",List.of("How much revenue did I generate?","What were my sales last month?","How much money came in from sales?")),
    Map.entry("value",List.of("How much is my inventory worth?","What is the total value of stock at selling prices?")),
    Map.entry("forecast",List.of("How many units will I sell?","Predict demand for this month","What are the sales projections?")),
    Map.entry("stock",List.of("What do I have in stock?","How many units are left on hand?","How many of these are available?")),
    Map.entry("expenses",List.of("How much did I spend on expenses?","Show operating expenses")),
    Map.entry("slow",List.of("Which products have no sales?","What has not sold this month?","Show me slow moving inventory")),
    Map.entry("units",List.of("How many units did I sell?","Number of items sold","Sales volume in units")),
    Map.entry("help",List.of("hello","Hi there","What can you do?","Help me use this assistant"))
  );
  record Question(@NotBlank @Size(max=500) String text){}
  record Match(String intent,String engine){}
  private static final class Index {
    final AllMiniLmL6V2QuantizedEmbeddingModel model=new AllMiniLmL6V2QuantizedEmbeddingModel();
    final List<String> labels=new ArrayList<>();
    final List<Embedding> vectors;
    Index(){
      List<TextSegment> samples=new ArrayList<>();
      TOPICS.forEach((key,examples)->examples.forEach(example->{
        labels.add(key); samples.add(TextSegment.from(example));
      }));
      vectors=model.embedAll(samples).content();
    }
    Match classify(String text){
      float[] query=model.embed(text).content().vector();
      String label="unknown";
      double best=0.32;
      for(int i=0;i<vectors.size();i++){
        float[] row=vectors.get(i).vector();
        double dot=0,aa=0,bb=0;
        for(int j=0;j<row.length;j++){
          dot+=row[j]*query[j];aa+=row[j]*row[j];bb+=query[j]*query[j];
        }
        double similarity=dot/Math.sqrt(aa*bb);
        if(similarity>best){best=similarity;label=labels.get(i);}
      }
      String q=text.toLowerCase(Locale.ROOT);
      if(q.matches(".*(how many|number of|quantity|units).*\\b(sell|sold)\\b.*")&&!q.contains("will"))label="units";
      if(q.matches(".*\\b(restock|reorder|replenish)[a-z]*\\b.*"))label="restock";
      if(q.matches(".*\\b(low stock|out of stock|running low)\\b.*"))label="low";
      if(q.contains("highest revenue")||q.contains("best selling"))label="best";
      if(q.matches(".*\\b(expir[a-z]*|use by)\\b.*"))label="expiry";
      if(q.contains("earnings after")||q.contains("profit"))label="profit";
      if(q.contains("inventory worth")||q.contains("value of")||q.contains("valuation"))label="value";
      if(q.contains("units are left")||q.contains("on hand"))label="stock";
      if(q.matches(".*(what if|simulate|scenario).*"))label="simulation";
      else if(q.matches(".*(budget|₹|inr |rs[.]? [0-9]).*"))label="budget";
      else if(q.matches(".*(dead stock|tied up|idle stock|blocked capital|slow.moving).*"))label="idle";
      else if(q.matches(".*(run out|stock.?out|stock cover|days left|days of stock).*"))label="coverage";
      return new Match(label,"MiniLM · on device");
    }
  }
  @org.springframework.beans.factory.annotation.Value("${app.embeddings:true}") private boolean embeddings=true;
  private volatile Index index;
  private synchronized Index getIndex(){
    if(index==null)index=new Index();
    return index;
  }
  @PostMapping("/api/assistant")
  Match classify(@Valid @RequestBody Question question){
    if(!embeddings)return new Match(null,"Inventory calculations");
    try{return getIndex().classify(question.text());}
    catch(RuntimeException|LinkageError error){
      org.slf4j.LoggerFactory.getLogger(getClass()).warn("MiniLM unavailable: {}",error.getClass().getSimpleName());
      return new Match(null,"Local examples");
    }
  }
}
