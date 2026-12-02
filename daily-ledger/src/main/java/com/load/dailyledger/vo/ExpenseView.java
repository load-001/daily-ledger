package com.load.dailyledger.vo;

import java.math.BigDecimal;
import java.time.LocalDate;

// 一条支出的对外视图：带上分类名称和图标，供前端展示
public record ExpenseView(
    Long id,
    BigDecimal amount,
    Long categoryId,
    String categoryName,
    String icon,
    LocalDate expenseDate,
    String note) {
}
