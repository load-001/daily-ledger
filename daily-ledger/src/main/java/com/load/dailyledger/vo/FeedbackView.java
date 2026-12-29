package com.load.dailyledger.vo;

import java.util.Date;

public record FeedbackView(
    Long id,
    Long userId,
    String email,
    String displayName,
    String type,
    String content,
    String contact,
    String status,
    Date createdAt,
    Date handledAt,
    Long handlerUserId) {
}
