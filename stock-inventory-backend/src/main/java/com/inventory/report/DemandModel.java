package com.inventory.report;

import java.util.Arrays;

// Least-squares trend over up to six complete calendar months.
// Zero-sale months count only after a product's first recorded sale.
class DemandModel {
  static Long predict(long[] units) {
    int n = units.length;
    if (n < 3) return null;
    double mean = Arrays.stream(units).average().orElseThrow();
    double center = (n - 1) / 2.0, covariance = 0, variance = 0;
    for (int i = 0; i < n; i++) {
      covariance += (i - center) * (units[i] - mean);
      variance += (i - center) * (i - center);
    }
    return Math.max(0, Math.round(mean + covariance / variance * (n - center)));
  }
}
