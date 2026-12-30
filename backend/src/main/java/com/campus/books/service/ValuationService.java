package com.campus.books.service;

import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** 自动估价：原价 × 成色系数 × 年限系数，给出价格区间。 */
@Service
public class ValuationService {
    public record Valuation(BigDecimal low, BigDecimal high, BigDecimal suggested) {}

    public Valuation estimate(BigDecimal origPrice, String condition, int years) {
        double condRate = switch (condition) {
            case "九五新" -> 0.75;
            case "九成新" -> 0.60;
            case "八成新" -> 0.45;
            default -> 0.30; // 七成新及以下
        };
        double yearRate = years <= 1 ? 0.95 : years <= 2 ? 0.85 : 0.70;
        double mid = origPrice.doubleValue() * condRate * yearRate;
        return new Valuation(
            bd(Math.max(3, mid * 0.85)),
            bd(Math.max(5, mid * 1.15)),
            bd(Math.max(4, mid)));
    }
    private BigDecimal bd(double v) {
        return BigDecimal.valueOf(v).setScale(0, RoundingMode.HALF_UP);
    }
}
