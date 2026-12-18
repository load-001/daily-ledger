package com.load.dailyledger;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 会话链路测试：真实登录下发 SESSION cookie → 带 cookie 访问 /me → 退出后同一 cookie 失效
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthSessionFlowTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String uniqueEmail() {
        return "sess_" + UUID.randomUUID() + "@test.com";
    }

    private void register(String email) throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", email, "password", "pass1234", "displayName", "sess"))))
            .andExpect(status().isOk());
    }

    private Cookie login(String email) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login").with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", email, "password", "pass1234"))))
            .andExpect(status().isOk())
            .andReturn();

        Cookie cookie = result.getResponse().getCookie("SESSION");
        assertNotNull(cookie, "登录响应应下发 SESSION cookie");
        return cookie;
    }

    @Test
    void loginCookieWorksForMeAndIsInvalidAfterLogout() throws Exception {
        String email = uniqueEmail();
        register(email);
        Cookie session = login(email);

        mvc.perform(get("/api/auth/me").cookie(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value(email));

        mvc.perform(post("/api/auth/logout").cookie(session).with(csrf()))
            .andExpect(status().isNoContent());

        mvc.perform(get("/api/auth/me").cookie(session))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void twoUsersCanHoldIndependentSessions() throws Exception {
        String emailA = uniqueEmail();
        String emailB = uniqueEmail();
        register(emailA);
        register(emailB);

        Cookie a = login(emailA);
        Cookie b = login(emailB);

        assertNotEquals(a.getValue(), b.getValue(), "两次登录应各自拿到不同的 session id");

        mvc.perform(get("/api/auth/me").cookie(a))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value(emailA));
        mvc.perform(get("/api/auth/me").cookie(b))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value(emailB));

        // 清掉测试产生的两个 session
        mvc.perform(post("/api/auth/logout").cookie(a).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(post("/api/auth/logout").cookie(b).with(csrf())).andExpect(status().isNoContent());
    }
}
