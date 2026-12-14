package com.load.dailyledger.service;

import com.load.dailyledger.dto.BudgetSaveRequest;
import com.load.dailyledger.mapper.BudgetsMapper;
import com.load.dailyledger.vo.BudgetView;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;

// 月度预算：每月一条，重复设置就覆盖
@Service
public class BudgetService {

    private final BudgetsMapper budgetsMapper;
    private final SummaryCache redisTemplate;

    public BudgetService(BudgetsMapper budgetsMapper, SummaryCache redisTemplate) {
        this.budgetsMapper = budgetsMapper;
        this.redisTemplate = redisTemplate;
    }

    // 月份统一解析成当月 1 号，存进 DATE 列
    private YearMonth parse(String month) {
        try {
            return YearMonth.parse(month);
        } catch (DateTimeParseException | NullPointerException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "month 格式应为 yyyy-MM");
        }
    }

    public BudgetView save(Long userId, String month, BudgetSaveRequest req) {
        YearMonth ym = parse(month);
        budgetsMapper.upsert(userId, ym.atDay(1), req.amount());
        redisTemplate.evictMonthly(userId, ym);        // 预算变了，月报里的使用率也要重算
        return new BudgetView(ym.toString(), req.amount());
    }

    public BudgetView get(Long userId, String month) {
        YearMonth ym = parse(month);
        return new BudgetView(ym.toString(), budgetsMapper.findAmount(userId, ym.atDay(1)));
    }
}
