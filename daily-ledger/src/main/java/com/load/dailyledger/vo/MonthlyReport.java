package com.load.dailyledger.vo;

import jakarta.validation.constraints.PastOrPresent;

import java.math.BigDecimal;
import java.util.List;

// 月报：总额、笔数、分类占比、预算使用率、环比、日均
// 字段为 null 的含义：budgetAmount 没设预算、budgetUsedPercent 没设预算或预算为 0、
// momPercent 上月消费为 0（无法算环比）
public record MonthlyReport(
        String month,
        BigDecimal total,
        Integer count,
        List<CategoryShare> byCategory,
        BigDecimal budgetAmount,
        BigDecimal budgetUsedPercent,
        BigDecimal lastMonthTotal,
        BigDecimal momPercent,
        BigDecimal dailyAverage,
        List<DailyAmount> dailyTrend,   // 整月每天，无消费为 0
        DailyAmount maxDay              // 空月为 null
         ) {
}
