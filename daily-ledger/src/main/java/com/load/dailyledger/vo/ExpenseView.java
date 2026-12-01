package com.load.dailyledger.vo;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ExpenseView(
    Long id,
    BigDecimal amount,
    Long categoryId,
    String categoryName,
    String icon,
    LocalDate expenseDate,
    String note) {
}
