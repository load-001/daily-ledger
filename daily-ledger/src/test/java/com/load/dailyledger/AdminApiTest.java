package com.load.dailyledger;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.load.dailyledger.auth.LoginUser;
import com.load.dailyledger.domain.AdminAuditLog;
import com.load.dailyledger.domain.Users;
import com.load.dailyledger.mapper.AdminAuditLogMapper;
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

// v1.1 管理员模块：权限矩阵、用户列表、启用/禁用、最后管理员保护、审计
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserMapper userMapper;
    @Autowired AdminAuditLogMapper auditMapper;
    @Autowired PasswordEncoder passwordEncoder;

    private Users newUser(String role, boolean enabled) {
        Users u = new Users();
        u.setEmail("adm_" + UUID.randomUUID() + "@test.com");
        u.setPasswordHash(passwordEncoder.encode("pass1234"));
        u.setDisplayName("admin-test");
        u.setRole(role);
        u.setEnabled(enabled);
        userMapper.insert(u);
        return u;
    }

    private LoginUser principal(Users u) {
        return new LoginUser(u.getId(), u.getEmail(), u.getDisplayName(), u.getPasswordHash(),
            u.getRole(), Boolean.TRUE.equals(u.getEnabled()));
    }

    private String statusBody(boolean enabled) throws Exception {
        return objectMapper.writeValueAsString(Map.of("enabled", enabled));
    }

    @Test
    void adminOverviewRequiresLoginAndAdminRole() throws Exception {
        // 匿名：401 JSON
        mvc.perform(get("/api/admin/overview"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value(401));

        // 普通 USER：403 JSON（不是 Spring 默认 Forbidden 文本）
        Users user = newUser("USER", true);
        mvc.perform(get("/api/admin/overview").with(user(principal(user))))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value(403))
            .andExpect(jsonPath("$.message").value("无权限访问"));

        // ADMIN：200，字段齐全
        Users admin = newUser("ADMIN", true);
        mvc.perform(get("/api/admin/overview").with(user(principal(admin))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.userCount").isNumber())
            .andExpect(jsonPath("$.enabledUserCount").isNumber())
            .andExpect(jsonPath("$.feedbackCount").isNumber())
            .andExpect(jsonPath("$.pendingFeedbackCount").isNumber())
            .andExpect(jsonPath("$.activityByHour.length()").value(24))
            .andExpect(jsonPath("$.activityByHour[0].hour").value(0))
            .andExpect(jsonPath("$.expenseCount").doesNotExist())
            .andExpect(jsonPath("$.totalExpense").doesNotExist());
    }

    @Test
    void adminUserListFiltersByKeywordAndNeverExposesPasswordHash() throws Exception {
        Users admin = newUser("ADMIN", true);
        Users found = newUser("USER", true);

        mvc.perform(get("/api/admin/users").with(user(principal(admin)))
                .param("keyword", found.getEmail()).param("page", "1").param("size", "20"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.total").value(1))
            .andExpect(jsonPath("$.records[0].email").value(found.getEmail()))
            .andExpect(jsonPath("$.records[0].role").value("USER"))
            .andExpect(jsonPath("$.records[0].enabled").value(true))
            .andExpect(jsonPath("$.records[0].createdAt").exists())
            .andExpect(jsonPath("$.records[0].passwordHash").doesNotExist())
            .andExpect(jsonPath("$.records[0].password_hash").doesNotExist());
    }

    @Test
    void adminUserListRejectsBadPaging() throws Exception {
        Users admin = newUser("ADMIN", true);
        mvc.perform(get("/api/admin/users").with(user(principal(admin))).param("page", "0"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void adminCanDisableThenEnableUserAndAuditIsWritten() throws Exception {
        Users admin = newUser("ADMIN", true);
        Users target = newUser("USER", true);

        mvc.perform(patch("/api/admin/users/" + target.getId() + "/status")
                .with(user(principal(admin))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(statusBody(false)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.enabled").value(false));

        assertFalse(Boolean.TRUE.equals(userMapper.selectById(target.getId()).getEnabled()));
        List<AdminAuditLog> logs = auditMapper.selectList(
            new LambdaQueryWrapper<AdminAuditLog>().eq(AdminAuditLog::getTargetUserId, target.getId()));
        assertEquals(1, logs.size());
        assertEquals("USER_DISABLE", logs.get(0).getAction());
        assertEquals(admin.getId(), logs.get(0).getAdminUserId());

        mvc.perform(patch("/api/admin/users/" + target.getId() + "/status")
                .with(user(principal(admin))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(statusBody(true)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.enabled").value(true));

        assertTrue(Boolean.TRUE.equals(userMapper.selectById(target.getId()).getEnabled()));
        assertEquals(2, auditMapper.selectCount(
            new LambdaQueryWrapper<AdminAuditLog>().eq(AdminAuditLog::getTargetUserId, target.getId())));
    }

    @Test
    void adminCannotDisableSelf() throws Exception {
        Users admin = newUser("ADMIN", true);

        mvc.perform(patch("/api/admin/users/" + admin.getId() + "/status")
                .with(user(principal(admin))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(statusBody(false)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("不能禁用自己"));

        assertTrue(Boolean.TRUE.equals(userMapper.selectById(admin.getId()).getEnabled()));
    }

    @Test
    void adminCannotDisableTheLastEnabledAdmin() throws Exception {
        // 测试事务内：先把库里原有 ADMIN 都置为禁用，自己控制“最后一个”的场景，结束后回滚
        userMapper.update(null, new LambdaUpdateWrapper<Users>()
            .eq(Users::getRole, "ADMIN").eq(Users::getEnabled, true).set(Users::getEnabled, false));

        Users target = newUser("ADMIN", true);
        LoginUser caller = new LoginUser(999001L, "caller@test.com", "caller", "x", "ADMIN", true);

        mvc.perform(patch("/api/admin/users/" + target.getId() + "/status")
                .with(user(caller)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(statusBody(false)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("不能禁用最后一个管理员"));

        assertTrue(Boolean.TRUE.equals(userMapper.selectById(target.getId()).getEnabled()));
    }

    @Test
    void disabledUserCannotLogin() throws Exception {
        Users target = newUser("USER", false);

        mvc.perform(post("/api/auth/login").with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", target.getEmail(), "password", "pass1234"))))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.message").value("账号已被禁用"));
    }

    @Test
    void registrationCannotSelfAssignAdminRole() throws Exception {
        String email = "register_" + UUID.randomUUID() + "@test.com";
        String body = objectMapper.writeValueAsString(Map.of(
            "email", email, "password", "pass1234", "displayName", "hacker", "role", "ADMIN"));

        mvc.perform(post("/api/auth/register").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.role").value("USER"));

        Users saved = userMapper.selectOne(new LambdaQueryWrapper<Users>().eq(Users::getEmail, email));
        assertNotNull(saved);
        assertEquals("USER", saved.getRole());
        assertTrue(Boolean.TRUE.equals(saved.getEnabled()));
    }

    @Test
    void statusNeedsEnabledFieldAndUnknownUserIs404() throws Exception {
        Users admin = newUser("ADMIN", true);

        mvc.perform(patch("/api/admin/users/" + admin.getId() + "/status")
                .with(user(principal(admin))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("参数校验失败"));

        mvc.perform(patch("/api/admin/users/987654321/status")
                .with(user(principal(admin))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(statusBody(false)))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("用户不存在"));
    }

    @Test
    void auditLogsListIsAdminOnlyAndIncludesNewRows() throws Exception {
        Users admin = newUser("ADMIN", true);
        Users target = newUser("USER", true);

        mvc.perform(get("/api/admin/audit-logs"))
            .andExpect(status().isUnauthorized());

        mvc.perform(get("/api/admin/audit-logs").with(user(principal(target))))
            .andExpect(status().isForbidden());

        mvc.perform(patch("/api/admin/users/" + target.getId() + "/status")
                .with(user(principal(admin))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(statusBody(false)))
            .andExpect(status().isOk());

        mvc.perform(get("/api/admin/audit-logs").with(user(principal(admin))).param("size", "100"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.records[0].action").value("USER_DISABLE"))
            .andExpect(jsonPath("$.records[0].adminUserId").value(admin.getId()))
            .andExpect(jsonPath("$.records[0].targetUserId").value(target.getId()))
            .andExpect(jsonPath("$.records[0].createdAt").exists());
    }

}