package com.load.dailyledger.controller;

import com.load.dailyledger.auth.CurrentUser;
import com.load.dailyledger.auth.LoginUser;
import com.load.dailyledger.dto.UserStatusRequest;
import com.load.dailyledger.service.AdminService;
import com.load.dailyledger.vo.AdminAuditLogView;
import com.load.dailyledger.vo.AdminOverview;
import com.load.dailyledger.vo.AdminUserView;
import com.load.dailyledger.vo.PageResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

// 管理员接口：SecurityConfig 里 /api/admin/** 全部要求 ROLE_ADMIN
@Tag(name = "管理员")
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @Operation(summary = "平台概览")
    @GetMapping("/overview")
    public AdminOverview overview() {
        return adminService.overview();
    }

    @Operation(summary = "用户列表")
    @GetMapping("/users")
    public PageResult<AdminUserView> users(@RequestParam(required = false) String keyword,
                                           @RequestParam(defaultValue = "1") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        return adminService.listUsers(keyword, page, size);
    }

    @Operation(summary = "审计日志")
    @GetMapping("/audit-logs")
    public PageResult<AdminAuditLogView> auditLogs(@RequestParam(defaultValue = "1") int page,
                                                    @RequestParam(defaultValue = "20") int size) {
        return adminService.listAuditLogs(page, size);
    }

    @Operation(summary = "启用/禁用用户")
    @PatchMapping("/users/{id}/status")
    public AdminUserView status(@PathVariable Long id,
                                @Valid @RequestBody UserStatusRequest request,
                                Authentication authentication) {
        LoginUser admin = CurrentUser.require(authentication);
        return adminService.changeStatus(admin.id(), id, request.enabled());
    }
}
