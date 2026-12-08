package com.load.dailyledger.vo;

import java.math.BigDecimal;

// 月报里的一项分类占比：金额 + 笔数 + 占比（百分比，两位小数）
public record CategoryShare(Long categoryId, String name, String icon,
                            BigDecimal amount, Integer count, BigDecimal percent) {
}
