package com.load.dailyledger.vo;

import com.load.dailyledger.domain.AdminAuditLog;

import java.util.Date;

public record AdminAuditLogView(
    Long id,
    Long adminUserId,
    String action,
    Long targetUserId,
    String detail,
    Date createdAt) {

    public static AdminAuditLogView of(AdminAuditLog log) {
        return new AdminAuditLogView(log.getId(), log.getAdminUserId(), log.getAction(),
            log.getTargetUserId(), log.getDetail(), log.getCreatedAt());
    }
}
