package com.load.dailyledger.controller;

import com.load.dailyledger.auth.CurrentUser;
import com.load.dailyledger.auth.LoginUser;
import com.load.dailyledger.dto.FeedbackStatusRequest;
import com.load.dailyledger.service.FeedbackService;
import com.load.dailyledger.vo.FeedbackView;
import com.load.dailyledger.vo.PageResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Tag(name = "管理员")
@RestController
@RequestMapping("/api/admin/feedback")
public class AdminFeedbackController {

    private final FeedbackService feedbackService;

    public AdminFeedbackController(FeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    @Operation(summary = "管理员反馈列表")
    @GetMapping
    public PageResult<FeedbackView> list(@RequestParam(required = false) String status,
                                          @RequestParam(defaultValue = "1") int page,
                                          @RequestParam(defaultValue = "20") int size) {
        return feedbackService.listForAdmin(status, page, size);
    }

    @Operation(summary = "标记反馈为已读或已处理")
    @PatchMapping("/{id}")
    public FeedbackView updateStatus(@PathVariable Long id,
                                     @Valid @RequestBody FeedbackStatusRequest request,
                                     Authentication authentication) {
        LoginUser admin = CurrentUser.require(authentication);
        return feedbackService.updateStatus(admin.id(), id, request.status());
    }
}
