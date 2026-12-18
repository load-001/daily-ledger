package com.load.dailyledger;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.load.dailyledger.auth.LoginUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// 认证 API 测试：注册、登录、失败限流、当前用户
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthApiTest {

    private static final String PASSWORD = "pass1234";
    private static final String IP = "203.0.113.7";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private StringRedisTemplate redis;

    private final List<String> usedEmails = new ArrayList<>();

    // 随机邮箱，避开上次残留在 Redis 的失败计数和库里的唯一索引
    private String uniqueEmail() {
        String email = "auth_" + UUID.randomUUID() + "@test.com";
        usedEmails.add(email);
        return email;
    }

    private String failKey(String email) {
        return "ledger:auth:fail:" + email + ":" + IP;
    }

    // Redis 不跟数据库事务回滚，限流 key 自己清
    @AfterEach
    void clearFailureCounters() {
        for (String email : usedEmails) {
            redis.delete(failKey(email));
        }
        usedEmails.clear();
    }

    private void register(String email) throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", email, "password", PASSWORD, "displayName", "tester"))))
            .andExpect(status().isOk());
    }

    private ResultActions loginAttempt(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").with(csrf())
                .with(req -> {
                    req.setRemoteAddr(IP);
                    return req;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", email, "password", password))));
    }

    @Test
    void registerThenRejectDuplicateEmail() throws Exception {
        String email = uniqueEmail();
        register(email);

        mvc.perform(post("/api/auth/register").with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", email, "password", PASSWORD, "displayName", "tester"))))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value(409))
            .andExpect(jsonPath("$.message").value("邮箱已注册"));
    }

    @Test
    void loginWithCorrectPasswordReturnsUser() throws Exception {
        String email = uniqueEmail();
        register(email);

        loginAttempt(email, PASSWORD)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value(email))
            .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void loginWithWrongPasswordReturns401() throws Exception {
        String email = uniqueEmail();
        register(email);

        loginAttempt(email, "wrong-password")
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value(401));
    }

    // 连续 5 次失败后，第 6 次即使密码正确也必须 429
    @Test
    void sixthAttemptIsBlockedEvenWithCorrectPassword() throws Exception {
        String email = uniqueEmail();
        register(email);

        for (int i = 0; i < 5; i++) {
            loginAttempt(email, "wrong-password").andExpect(status().isUnauthorized());
        }

        loginAttempt(email, PASSWORD)
            .andExpect(status().is(429))
            .andExpect(header().string("Retry-After", "300"))
            .andExpect(content().string(""));
    }

    // 成功登录会清零失败计数：错 3 次 → 成功 → 再错 4 次也不锁
    @Test
    void successfulLoginClearsFailureCount() throws Exception {
        String email = uniqueEmail();
        register(email);

        for (int i = 0; i < 3; i++) {
            loginAttempt(email, "wrong-password").andExpect(status().isUnauthorized());
        }
        assertTrue(Boolean.TRUE.equals(redis.hasKey(failKey(email))));

        loginAttempt(email, PASSWORD).andExpect(status().isOk());
        assertEquals(Boolean.FALSE, redis.hasKey(failKey(email)));

        for (int i = 0; i < 4; i++) {
            loginAttempt(email, "wrong-password").andExpect(status().isUnauthorized());
        }
    }

    @Test
    void meRequiresLoginAndAcceptsAuthenticatedPrincipal() throws Exception {
        mvc.perform(get("/api/auth/me"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value(401));

        LoginUser me = new LoginUser(930001L, "me@test.com", "me", "x");
        mvc.perform(get("/api/auth/me").with(user(me)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("me@test.com"));
    }

    @Test
    void logoutWithCsrfReturns204() throws Exception {
        LoginUser me = new LoginUser(930002L, "logout@test.com", "logout", "x");

        mvc.perform(post("/api/auth/logout").with(user(me)).with(csrf()))
            .andExpect(status().isNoContent());
    }
}
