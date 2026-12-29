package com.load.dailyledger.vo;

import java.util.List;

// 平台级只读概览（管理员）：只含用户/反馈计数 + 时段分布，不含金额或流水明细
public record AdminOverview(
    long userCount,
    long enabledUserCount,
    long feedbackCount,
    long pendingFeedbackCount,
    List<HourlyActivity> activityByHour) {
}
