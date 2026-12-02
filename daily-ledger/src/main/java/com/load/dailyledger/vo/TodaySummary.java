package com.load.dailyledger.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

// 今日汇总：日期、总额、总笔数、各分类小计（按金额降序）
public record TodaySummary(
    LocalDate date,
    BigDecimal total,
    Integer count,
    List<CategoryTotal> byCategory) {
}
