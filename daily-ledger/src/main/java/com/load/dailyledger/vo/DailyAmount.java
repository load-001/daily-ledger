package com.load.dailyledger.vo;

import java.math.BigDecimal;
import java.time.LocalDate;

// 一天的总支出；趋势图的一个点，也是最大支出日的返回结构
public record DailyAmount(LocalDate date, BigDecimal amount) {
}
