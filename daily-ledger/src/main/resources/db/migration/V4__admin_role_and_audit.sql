-- V4: 管理员角色、启用状态、管理员操作审计
-- 注意：TiDB 不允许同一条 ALTER 中 AFTER 引用刚新增的列，所以拆成两条
ALTER TABLE `users`
  ADD COLUMN `role` VARCHAR(16) NOT NULL DEFAULT 'USER' COMMENT 'USER / ADMIN' AFTER `display_name`;

ALTER TABLE `users`
  ADD COLUMN `enabled` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '1=启用，0=禁用' AFTER `role`;

CREATE TABLE `admin_audit_log` (
                                 `id`            BIGINT       NOT NULL AUTO_INCREMENT,
                                 `admin_user_id` BIGINT       NOT NULL,
                                 `action`        VARCHAR(40)  NOT NULL COMMENT 'USER_ENABLE / USER_DISABLE',
                                 `target_user_id` BIGINT      NOT NULL,
                                 `detail`        VARCHAR(500) NOT NULL DEFAULT '',
                                 `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                 PRIMARY KEY (`id`),
                                 KEY `idx_admin_audit_admin_time` (`admin_user_id`, `created_at`),
                                 KEY `idx_admin_audit_target_time` (`target_user_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='管理员操作审计日志';