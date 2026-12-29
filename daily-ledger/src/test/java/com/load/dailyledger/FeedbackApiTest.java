package com.load.dailyledger;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.load.dailyledger.auth.LoginUser;
import com.load.dailyledger.domain.AdminAuditLog;
import com.load.dailyledger.domain.UserFeedback;
import com.load.dailyledger.domain.Users;
import com.load.dailyledger.mapper.AdminAuditLogMapper;
import com.load.dailyledger.mapper.UserFeedbackMapper;
import com.load.dailyledger.mapper.UserMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// v1.2 用户反馈：提交、管理员列表/筛选、READ→RESOLVED、审计、权限
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FeedbackApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserMapper userMapper;
    @Autowired UserFeedbackMapper feedbackMapper;
    @Autowired AdminAuditLogMapper auditMapper;
    @Autowired PasswordEncoder passwordEncoder;

    private Users newUser(String role) {
        Users u = new Users();
        u.setEmail("fb_" + UUID.randomUUID() + "@test.com");
        u.setPasswordHash(passwordEncoder.encode("pass1234"));
        u.setDisplayName("feedback-test");
        u.setRole(role);
        u.setEnabled(true);
        userMapper.insert(u);
        return u;
    }

    private LoginUser principal(Users u) {
        return new LoginUser(u.getId(), u.getEmail(), u.getDisplayName(), u.getPasswordHash(),
            u.getRole(), Boolean.TRUE.equals(u.getEnabled()));
    }

    private String createBody(String type, String content) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
            "type", type, "content", content, "contact", "wechat: tester"));
    }

    @Test
    void userCreatesFeedbackAndAdminListShowsIt() throws Exception {
        Users user = newUser("USER");
        Users admin = newUser("ADMIN");

        var created = mvc.perform(post("/api/feedback")
                .with(user(principal(user))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(createBody("BUG", "报表日期不对")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").isNumber())
            .andExpect(jsonPath("$.userId").value(user.getId()))
            .andExpect(jsonPath("$.email").value(user.getEmail()))
            .andExpect(jsonPath("$.displayName").value("feedback-test"))
            .andExpect(jsonPath("$.type").value("BUG"))
            .andExpect(jsonPath("$.content").value("报表日期不对"))
            .andExpect(jsonPath("$.status").value("NEW"))
            .andExpect(jsonPath("$.createdAt").exists())
            .andReturn();
        long id = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        String body = mvc.perform(get("/api/admin/feedback").param("status", "NEW")
                .param("page", "1").param("size", "100").with(user(principal(admin))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.records[0].id").value(id))
            .andExpect(jsonPath("$.records[0].content").value("报表日期不对"))
            .andExpect(jsonPath("$.records[0].email").value(user.getEmail()))
            .andReturn().getResponse().getContentAsString();
        JsonNode page = objectMapper.readTree(body);
        assertEquals(user.getId(), page.get("records").get(0).get("userId").asLong());
    }

    @Test
    void emptyOrInvalidContentGets400AndAnonymousGets401() throws Exception {
        Users user = newUser("USER");

        mvc.perform(post("/api/feedback").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(createBody("BUG", "x")))
            .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/feedback").with(user(principal(user))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(createBody("BUG", "   ")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value(400));

        mvc.perform(post("/api/feedback").with(user(principal(user))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(createBody("NOT_A_TYPE", "内容")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("type 只能是 BUG / SUGGESTION / OTHER"));
    }

    @Test
    void omittedTypeDefaultsToOther() throws Exception {
        Users user = newUser("USER");
        String body = objectMapper.writeValueAsString(Map.of("content", "没有任何分类"));
        mvc.perform(post("/api/feedback").with(user(principal(user))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.type").value("OTHER"));
    }

    @Test
    void adminFeedbackEndpointsRequireAdminRole() throws Exception {
        Users user = newUser("USER");

        mvc.perform(get("/api/admin/feedback"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value(401));

        mvc.perform(get("/api/admin/feedback").with(user(principal(user))))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    void adminMarksReadThenResolvedAndAuditIsWritten() throws Exception {
        Users user = newUser("USER");
        Users admin = newUser("ADMIN");
        String created = mvc.perform(post("/api/feedback").with(user(principal(user))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(createBody("SUGGESTION", "加导出功能")))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = objectMapper.readTree(created).get("id").asLong();

        mvc.perform(patch("/api/admin/feedback/" + id).with(user(principal(admin))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"READ\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("READ"))
            .andExpect(jsonPath("$.handledAt").doesNotExist())
            .andExpect(jsonPath("$.handlerUserId").doesNotExist());

        mvc.perform(patch("/api/admin/feedback/" + id).with(user(principal(admin))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"RESOLVED\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("RESOLVED"))
            .andExpect(jsonPath("$.handledAt").exists())
            .andExpect(jsonPath("$.handlerUserId").value(admin.getId()));

        List<AdminAuditLog> logs = auditMapper.selectList(new LambdaQueryWrapper<AdminAuditLog>()
            .eq(AdminAuditLog::getTargetUserId, user.getId())
            .eq(AdminAuditLog::getAction, "FEEDBACK_HANDLE"));
        assertEquals(2, logs.size());
        assertTrue(logs.stream().anyMatch(x -> x.getDetail().contains("status=RESOLVED")));
        assertFalse(logs.stream().anyMatch(x -> x.getDetail().contains("报表")));

        mvc.perform(patch("/api/admin/feedback/" + id).with(user(principal(admin))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"READ\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("该反馈已处理"));
    }

    @Test
    void adminFeedbackListRejectsBadStatusFilterAndTooLargePage() throws Exception {
        Users admin = newUser("ADMIN");

        mvc.perform(get("/api/admin/feedback").param("status", "BAD").with(user(principal(admin))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value(400))
            .andExpect(jsonPath("$.message").value("status 参数无效"));

        mvc.perform(get("/api/admin/feedback").param("page", "0").with(user(principal(admin))))
            .andExpect(status().isBadRequest());
    }

    @Test
    void onlyKnownStatusCanBeSetAndUnknownFeedbackIs404() throws Exception {
        Users admin = newUser("ADMIN");
        mvc.perform(patch("/api/admin/feedback/987654321").with(user(principal(admin))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"READ\"}"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("反馈不存在"));

        Users user = newUser("USER");
        String created = mvc.perform(post("/api/feedback").with(user(principal(user))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(createBody("BUG", "xxx")))
            .andReturn().getResponse().getContentAsString();
        long id = objectMapper.readTree(created).get("id").asLong();
        mvc.perform(patch("/api/admin/feedback/" + id).with(user(principal(admin))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"NEW\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("status 只能是 READ 或 RESOLVED"));
    }
}
