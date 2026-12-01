package com.load.dailyledger.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ExpenseCreateRequest(

        @NotNull(message = "金额不能为空")
        @DecimalMin(value = "0.01", message = "金额必须大于 0")
        @DecimalMax(value = "9999999999.99", message = "金额超出上限")
        @Digits(integer = 10, fraction = 2, message = "金额最多两位小数")
        BigDecimal amount,

        @NotNull(message = "分类不能为空")
        Long categoryId,

        @NotNull(message = "消费日期不能为空")
        @PastOrPresent(message = "不能记未来日期")
        LocalDate expenseDate,

        @Size(max = 200, message = "备注最多 200 字")
        String note) {
}
