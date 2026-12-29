package com.load.dailyledger.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FeedbackCreateRequest(
    @Size(max = 16) String type,
    @NotBlank(message = "内容不能为空")
    @Size(max = 1000, message = "内容最多 1000 字")
    String content,
    @Size(max = 100) String contact) {
}
