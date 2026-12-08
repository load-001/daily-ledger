package com.load.dailyledger.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

// 设置月度预算的入参：只允许一个正数金额
public record BudgetSaveRequest(

        @NotNull(message = "预算金额不能为空")
        @DecimalMin(value = "0.01", message = "预算必须大于 0")
        @DecimalMax(value = "9999999999.99", message = "预算超出上限")
        @Digits(integer = 10, fraction = 2, message = "预算最多两位小数")
        BigDecimal amount) {
}
