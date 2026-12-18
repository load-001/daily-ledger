package com.load.dailyledger.exception;

import com.load.dailyledger.vo.ErrorResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.List;

// 全局异常处理：controller 层抛出的异常统一成 {code,message,errors}
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // 参数校验失败：逐条列成 字段: 原因
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleInvalid(MethodArgumentNotValidException e) {
        List<String> errors = e.getBindingResult().getFieldErrors().stream()
            .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
            .toList();
        return ResponseEntity.badRequest().body(new ErrorResponse(400, "参数校验失败", errors));
    }

    // 请求体不是合法 JSON，或字段类型对不上（比如 amount 传了字符串）
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadable(HttpMessageNotReadableException e) {
        return ResponseEntity.badRequest().body(new ErrorResponse(400, "请求体格式错误", null));
    }

    // 业务里抛的 ResponseStatusException，保留原来的状态码和文案
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponse> handleStatus(ResponseStatusException e) {
        int code = e.getStatusCode().value();
        String message = e.getReason() == null ? e.getStatusCode().toString() : e.getReason();
        return ResponseEntity.status(code).body(new ErrorResponse(code, message, null));
    }

    // HTTP 方法不支持（把 GET 写成 POST 之类）：必须回 405，不能落到兜底 500
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethod(HttpRequestMethodNotSupportedException e) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
            .body(new ErrorResponse(405, "请求方法不支持: " + e.getMethod(), null));
    }

    // 路径不存在：Spring 6.1 起抛 NoResourceFoundException
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(NoResourceFoundException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(new ErrorResponse(404, "接口不存在", null));
    }

    // 请求参数类型不对（如 categoryId=abc）：返回 400，不要被 Exception 兜底成 500
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        return ResponseEntity.badRequest()
            .body(new ErrorResponse(400, "参数类型错误: " + e.getName(), null));
    }

    // 兜底：日志留完整堆栈，响应只给一句通用文案
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleOther(Exception e) {
        log.error("未处理的异常: {}", e.getClass().getName(), e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(new ErrorResponse(500, "服务器内部错误", null));
    }
}
