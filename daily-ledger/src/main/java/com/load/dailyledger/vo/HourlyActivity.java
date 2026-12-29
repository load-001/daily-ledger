package com.load.dailyledger.vo;

// 管理员概览用：所有用户在某小时（0-23）的记账记录数；只含时段统计，不含金额明细
public record HourlyActivity(int hour, long count) {
}
