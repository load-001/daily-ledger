package com.load.dailyledger.vo;

import java.math.BigDecimal;

// 汇总里单个分类的小计：分类信息 + 金额合计 + 笔数
public record CategoryTotal(
    Long categoryId,
    String name,
    String icon,
    BigDecimal totalAmount,
    Integer expenseCount) {
}
