package com.load.dailyledger.vo;

import java.math.BigDecimal;

// 月度预算视图：amount 为 null 表示这个月还没设置过
public record BudgetView(String month, BigDecimal amount) {
}
