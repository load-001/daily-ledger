-- V5: 用户反馈
CREATE TABLE `user_feedback` (
                               `id`              BIGINT        NOT NULL AUTO_INCREMENT,
                               `user_id`         BIGINT        NOT NULL,
                               `type`            VARCHAR(16)   NOT NULL DEFAULT 'OTHER' COMMENT 'BUG / SUGGESTION / OTHER',
                               `content`         VARCHAR(1000) NOT NULL,
                               `contact`         VARCHAR(100)  NOT NULL DEFAULT '',
                               `status`          VARCHAR(16)   NOT NULL DEFAULT 'NEW' COMMENT 'NEW / READ / RESOLVED',
                               `created_at`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
                               `updated_at`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                               `handled_at`      DATETIME      NULL DEFAULT NULL,
                               `handler_user_id` BIGINT        NULL DEFAULT NULL,
                               PRIMARY KEY (`id`),
                               KEY `idx_feedback_user_time` (`user_id`, `created_at`),
                               KEY `idx_feedback_status_time` (`status`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户反馈';
