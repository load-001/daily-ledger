package com.load.dailyledger.controller;

import com.load.dailyledger.auth.CurrentUser;
import com.load.dailyledger.auth.LoginUser;
import com.load.dailyledger.dto.BudgetSaveRequest;
import com.load.dailyledger.service.BudgetService;
import com.load.dailyledger.vo.BudgetView;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

// 预算接口：按月设置和查询
@RestController
@RequestMapping("/api/budgets")
public class BudgetController {

    private final BudgetService budgetService;

    public BudgetController(BudgetService budgetService) {
        this.budgetService = budgetService;
    }

    // 设置某月预算，重复设置即覆盖
    @PutMapping("/{month}")
    public BudgetView save(@PathVariable String month,
                           @Valid @RequestBody BudgetSaveRequest req,
                           Authentication authentication) {
        LoginUser me = CurrentUser.require(authentication);
        return budgetService.save(me.id(), month, req);
    }

    // 查某月预算，没设置过 amount 为 null
    @GetMapping("/{month}")
    public BudgetView get(@PathVariable String month, Authentication authentication) {
        LoginUser me = CurrentUser.require(authentication);
        return budgetService.get(me.id(), month);
    }
}
