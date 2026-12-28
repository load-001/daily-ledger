package com.load.dailyledger.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

// 管理员操作审计：只记谁对哪个用户做了什么，不记录密码/token
@TableName("admin_audit_log")
@Data
public class AdminAuditLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long adminUserId;

    private String action;

    private Long targetUserId;

    private String detail;

    private Date createdAt;
}
