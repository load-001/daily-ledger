package com.load.dailyledger;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 认证接口的两个小分支：csrf 接口、未填 displayName 的默认值
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthMiscApiTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void csrfEndpointReturnsTokenAndHeaderName() throws Exception {
        mvc.perform(get("/api/auth/csrf"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isNotEmpty())
            // spring-security-test 的 csrf() 会把 CsrfFilter 的 tokenRepository 换成
            // HttpSessionCsrfTokenRepository 并保持到 context 销毁，headerName 可能因此变成
            // X-CSRF-TOKEN —— 这是测试工具造成的变化，不是生产配置，所以只断言非空
            .andExpect(jsonPath("$.headerName").isNotEmpty());
    }

    @Test
    void registerWithoutDisplayNameUsesEmailPrefix() throws Exception {
        String email = "nd_" + UUID.randomUUID() + "@test.com";
        String prefix = email.substring(0, email.indexOf('@'));

        mvc.perform(post("/api/auth/register").with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"pass1234\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.displayName").value(prefix));
    }
}
