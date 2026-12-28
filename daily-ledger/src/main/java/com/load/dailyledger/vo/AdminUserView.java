package com.load.dailyledger.vo;

import com.load.dailyledger.domain.Users;

import java.util.Date;

// 管理员看到的用户列表行：显式挑字段，绝不带 passwordHash
public record AdminUserView(
    Long id,
    String email,
    String displayName,
    String role,
    boolean enabled,
    Date createdAt) {

    public static AdminUserView of(Users user) {
        return new AdminUserView(
            user.getId(),
            user.getEmail(),
            user.getDisplayName(),
            user.getRole(),
            Boolean.TRUE.equals(user.getEnabled()),
            user.getCreatedAt());
    }
}
