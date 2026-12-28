package com.load.dailyledger.vo;

import java.math.BigDecimal;

// 平台级只读概览（管理员），这里只有聚合数字，不含任何用户的流水明细
public record AdminOverview(
    long userCount,
    long enabledUserCount,
    long expenseCount,
    BigDecimal totalExpense) {
}
