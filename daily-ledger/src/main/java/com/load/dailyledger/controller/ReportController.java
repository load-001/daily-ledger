package com.load.dailyledger.controller;

import com.load.dailyledger.auth.CurrentUser;
import com.load.dailyledger.auth.LoginUser;
import com.load.dailyledger.service.ReportService;
import com.load.dailyledger.vo.MonthlyReport;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// 报表接口
@Tag(name = "月报")
@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    // 月报：不传 month 就是当前月
    @Operation(summary = "月度报告", description = "总额、分类占比、预算使用率、环比、日均、每日趋势、最大支出日")
    @GetMapping("/monthly")
    public MonthlyReport monthly(@RequestParam(required = false) String month,
                                 Authentication authentication) {
        LoginUser me = CurrentUser.require(authentication);
        return reportService.monthly(me.id(), month);
    }
}
