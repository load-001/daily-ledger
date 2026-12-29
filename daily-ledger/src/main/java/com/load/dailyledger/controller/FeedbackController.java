package com.load.dailyledger.controller;

import com.load.dailyledger.auth.CurrentUser;
import com.load.dailyledger.auth.LoginUser;
import com.load.dailyledger.dto.FeedbackCreateRequest;
import com.load.dailyledger.service.FeedbackService;
import com.load.dailyledger.vo.FeedbackView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Tag(name = "用户反馈")
@RestController
@RequestMapping("/api/feedback")
public class FeedbackController {

    private final FeedbackService feedbackService;

    public FeedbackController(FeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    @Operation(summary = "提交反馈")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FeedbackView create(@Valid @RequestBody FeedbackCreateRequest request,
                               Authentication authentication) {
        LoginUser user = CurrentUser.require(authentication);
        return feedbackService.create(user.id(), request);
    }
}
