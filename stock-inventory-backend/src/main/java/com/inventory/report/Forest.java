package com.inventory.report;

import java.util.*;
import java.util.stream.IntStream;

// Bagged regression trees with random feature subsampling over lagged demand.
class Forest {
  static Long forecast(long[] series){
    if(series.length<8)return null;
    Random random=new Random(42);
    double total=0;
    for(int tree=0;tree<48;tree++){
      int[] sample=IntStream.generate(()->3+random.nextInt(series.length-3)).limit(series.length-3).toArray();
      total+=estimate(series,sample,random,0);
    }
    return Math.max(0,Math.round(total/48));
  }
  private static double mean(long[] y,int[] rows){
    return Arrays.stream(rows).mapToDouble(i->y[i]).average().orElse(0);
  }
  private static double loss(long[] y,int[] rows){
    double avg=mean(y,rows);
    return Arrays.stream(rows).mapToDouble(i->Math.pow(y[i]-avg,2)).sum();
  }
  private static double estimate(long[] y,int[] rows,Random rng,int depth){
    if(rows.length<3||depth>=5)return mean(y,rows);
    int skip=rng.nextInt(3)+1;
    int[] chosen=null;
    double best=loss(y,rows);
    for(int k=1;k<=3;k++){
      if(k==skip)continue;
      final int lag=k;
      for(int i:rows){
        long pivot=y[i-lag];
        int[] left=Arrays.stream(rows).filter(j->y[j-lag]<=pivot).toArray();
        if(left.length==rows.length)continue;
        int[] right=Arrays.stream(rows).filter(j->y[j-lag]>pivot).toArray();
        double cost=loss(y,left)+loss(y,right);
        if(cost<best){
          best=cost;
          chosen=y[y.length-lag]<=pivot?left:right;
        }
      }
    }
    return chosen==null?mean(y,rows):estimate(y,chosen,rng,depth+1);
  }
}
