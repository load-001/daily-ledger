package com.load.dailyledger.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

// 统一错误响应：errors 只在参数校验失败时出现，其余情况整个字段不序列化
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(int code, String message, List<String> errors) {
}
