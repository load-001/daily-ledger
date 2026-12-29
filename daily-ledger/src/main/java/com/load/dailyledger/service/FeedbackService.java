package com.load.dailyledger.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.load.dailyledger.domain.AdminAuditLog;
import com.load.dailyledger.domain.UserFeedback;
import com.load.dailyledger.dto.FeedbackCreateRequest;
import com.load.dailyledger.mapper.AdminAuditLogMapper;
import com.load.dailyledger.mapper.UserFeedbackMapper;
import com.load.dailyledger.vo.FeedbackView;
import com.load.dailyledger.vo.PageResult;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Date;
import java.util.List;
import java.util.Set;

@Service
public class FeedbackService {

    private static final Set<String> TYPES = Set.of("BUG", "SUGGESTION", "OTHER");
    private static final Set<String> STATUSES = Set.of("NEW", "READ", "RESOLVED");

    private final UserFeedbackMapper feedbackMapper;
    private final AdminAuditLogMapper auditMapper;

    public FeedbackService(UserFeedbackMapper feedbackMapper, AdminAuditLogMapper auditMapper) {
        this.feedbackMapper = feedbackMapper;
        this.auditMapper = auditMapper;
    }

    // 用户提交反馈：userId 来自 Session，不在请求体里
    @Transactional
    public FeedbackView create(Long userId, FeedbackCreateRequest request) {
        String type = request.type() == null || request.type().isBlank()
            ? "OTHER" : request.type().trim();
        if (!TYPES.contains(type)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "type 只能是 BUG / SUGGESTION / OTHER");
        }

        String content = request.content() == null ? "" : request.content().trim();
        if (content.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "内容不能为空");
        }

        UserFeedback feedback = new UserFeedback();
        feedback.setUserId(userId);
        feedback.setType(type);
        feedback.setContent(content);
        feedback.setContact(request.contact() == null ? "" : request.contact().trim());
        feedback.setStatus("NEW");
        feedbackMapper.insert(feedback);
        return feedbackMapper.findView(feedback.getId());
    }

    // 管理员看反馈列表
    public PageResult<FeedbackView> listForAdmin(String status, int page, int size) {
        if (page < 1 || size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "page 必须 >= 1，size 必须在 1~100");
        }
        String filter = status == null ? "" : status.trim();
        if (!filter.isEmpty() && !STATUSES.contains(filter)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "status 参数无效");
        }
        String statusFilter = filter.isEmpty() ? null : filter;

        long total = feedbackMapper.countForAdmin(statusFilter);
        List<FeedbackView> records = feedbackMapper.pageForAdmin(
            statusFilter, (long) (page - 1) * size, size);
        return PageResult.of(records, total, page, size);
    }

    // 管理员把反馈标记为 READ / RESOLVED
    @Transactional
    public FeedbackView updateStatus(Long adminId, Long feedbackId, String status) {
        String target = status == null ? "" : status.trim();
        if (!"READ".equals(target) && !"RESOLVED".equals(target)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "status 只能是 READ 或 RESOLVED");
        }

        UserFeedback feedback = feedbackMapper.selectById(feedbackId);
        if (feedback == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "反馈不存在");
        }
        if ("RESOLVED".equals(feedback.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "该反馈已处理");
        }

        if (!target.equals(feedback.getStatus())) {
            LambdaUpdateWrapper<UserFeedback> update = new LambdaUpdateWrapper<UserFeedback>()
                .eq(UserFeedback::getId, feedbackId)
                .set(UserFeedback::getStatus, target);
            if ("RESOLVED".equals(target)) {
                update.set(UserFeedback::getHandledAt, new Date())
                    .set(UserFeedback::getHandlerUserId, adminId);
            }
            int updated = feedbackMapper.update(null, update);
            if (updated == 0) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "反馈不存在");
            }

            AdminAuditLog audit = new AdminAuditLog();
            audit.setAdminUserId(adminId);
            audit.setAction("FEEDBACK_HANDLE");
            audit.setTargetUserId(feedback.getUserId());
            audit.setDetail("feedbackId=" + feedbackId + ", status=" + target);
            audit.setCreatedAt(new Date());
            auditMapper.insert(audit);
        }
        return feedbackMapper.findView(feedbackId);
    }
}
