package com.load.dailyledger.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.load.dailyledger.domain.UserFeedback;
import com.load.dailyledger.vo.FeedbackView;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface UserFeedbackMapper extends BaseMapper<UserFeedback> {

    @Select("""
            <script>
            SELECT f.id, f.user_id AS userId, u.email, u.display_name AS displayName,
                   f.type, f.content, f.contact, f.status,
                   f.created_at AS createdAt, f.handled_at AS handledAt,
                   f.handler_user_id AS handlerUserId
            FROM user_feedback f
            JOIN users u ON u.id = f.user_id
            <where>
                <if test="status != null"> f.status = #{status} </if>
            </where>
            ORDER BY f.created_at DESC, f.id DESC
            LIMIT #{size} OFFSET #{offset}
            </script>
            """)
    List<FeedbackView> pageForAdmin(@Param("status") String status,
                                    @Param("offset") long offset,
                                    @Param("size") int size);

    @Select("""
            <script>
            SELECT COUNT(*)
            FROM user_feedback
            <where>
                <if test="status != null"> status = #{status} </if>
            </where>
            </script>
            """)
    long countForAdmin(@Param("status") String status);

    @Select("""
            SELECT f.id, f.user_id AS userId, u.email, u.display_name AS displayName,
                   f.type, f.content, f.contact, f.status,
                   f.created_at AS createdAt, f.handled_at AS handledAt,
                   f.handler_user_id AS handlerUserId
            FROM user_feedback f
            JOIN users u ON u.id = f.user_id
            WHERE f.id = #{id}
            """)
    FeedbackView findView(@Param("id") Long id);
}
