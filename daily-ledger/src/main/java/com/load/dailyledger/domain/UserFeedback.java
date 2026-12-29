package com.load.dailyledger.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

@TableName("user_feedback")
@Data
public class UserFeedback {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String type;

    private String content;

    private String contact;

    private String status;

    private Date createdAt;

    private Date updatedAt;

    private Date handledAt;

    private Long handlerUserId;
}
