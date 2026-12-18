package com.load.dailyledger;

import com.load.dailyledger.auth.LoginUser;
import com.load.dailyledger.exception.GlobalExceptionHandler;
import com.load.dailyledger.vo.ErrorResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.ZoneId;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// 全局异常处理测试：各类异常都要变成统一 ErrorResponse 和正确的状态码
@SpringBootTest
@AutoConfigureMockMvc
class ExceptionHandlerApiTest {

    private static final LoginUser ME = new LoginUser(970001L, "handler@test.com", "handler", "x");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private GlobalExceptionHandler handler;

    @Test
    void validationErrorReturns400WithFieldErrors() throws Exception {
        String today = LocalDate.now(ZoneId.of("Asia/Shanghai")).toString();
        String body = "{\"amount\":0,\"categoryId\":1,\"expenseDate\":\"" + today + "\",\"note\":\"\"}";

        mvc.perform(post("/api/expenses").with(user(ME)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value(400))
            .andExpect(jsonPath("$.message").value("参数校验失败"))
            .andExpect(jsonPath("$.errors[0]").value(containsString("amount")));
    }

    @Test
    void malformedJsonReturns400WithMessage() throws Exception {
        mvc.perform(post("/api/expenses").with(user(ME)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value(400))
            .andExpect(jsonPath("$.message").value("请求体格式错误"));
    }

    @Test
    void wrongHttpMethodReturns405NotEmpty500() throws Exception {
        mvc.perform(delete("/api/categories").with(user(ME)).with(csrf()))
            .andExpect(status().isMethodNotAllowed())
            .andExpect(jsonPath("$.code").value(405))
            .andExpect(jsonPath("$.message").value("请求方法不支持: DELETE"));
    }

    @Test
    void unknownPathReturns404WithMessage() throws Exception {
        mvc.perform(get("/api/no-such-endpoint").with(user(ME)))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value(404))
            .andExpect(jsonPath("$.message").value("接口不存在"));
    }

    @Test
    void unexpectedExceptionReturnsGeneric500WithoutDetails() {
        ResponseEntity<ErrorResponse> res = handler.handleOther(new RuntimeException("boom"));

        assertEquals(500, res.getStatusCode().value());
        assertNotNull(res.getBody());
        assertEquals(500, res.getBody().code());
        assertEquals("服务器内部错误", res.getBody().message());
        assertNull(res.getBody().errors());
    }
}
