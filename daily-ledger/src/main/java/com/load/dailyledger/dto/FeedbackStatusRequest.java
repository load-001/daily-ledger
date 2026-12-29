package com.load.dailyledger.dto;

import jakarta.validation.constraints.NotBlank;

public record FeedbackStatusRequest(
    @NotBlank(message = "状态不能为空")
    String status) {
}
