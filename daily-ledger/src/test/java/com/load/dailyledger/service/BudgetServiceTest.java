package com.load.dailyledger.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.load.dailyledger.domain.Budgets;
import com.load.dailyledger.dto.BudgetSaveRequest;
import com.load.dailyledger.mapper.BudgetsMapper;
import com.load.dailyledger.vo.BudgetView;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

// 月度预算测试：未设置返回 null、重复设置是覆盖而不是新增、非法月份回 400
@SpringBootTest
@Transactional
class BudgetServiceTest {

    private static final Long TEST_USER = 920001L;

    @Autowired
    private BudgetService budgetService;

    @Autowired
    private BudgetsMapper budgetsMapper;

    private long rowCount(Long userId, LocalDate month) {
        return budgetsMapper.selectCount(new LambdaQueryWrapper<Budgets>()
            .eq(Budgets::getUserId, userId)
            .eq(Budgets::getBudgetMonth, month));
    }

    // 没设置过的月份：amount 为 null，不能抛异常
    @Test
    void getUnsetMonthReturnsNullAmount() {
        BudgetView v = budgetService.get(TEST_USER, "2025-10");

        assertEquals("2025-10", v.month());
        assertNull(v.amount());
    }

    // 设过再设：金额被覆盖，表里始终只有一行
    @Test
    void saveThenGetAndOverwriteStaysOneRow() {
        budgetService.save(TEST_USER, "2025-10", new BudgetSaveRequest(new BigDecimal("3000.00")));
        BudgetView first = budgetService.get(TEST_USER, "2025-10");
        assertEquals(0, new BigDecimal("3000.00").compareTo(first.amount()));
        assertEquals(1L, rowCount(TEST_USER, LocalDate.of(2025, 10, 1)));

        budgetService.save(TEST_USER, "2025-10", new BudgetSaveRequest(new BigDecimal("3500.00")));
        BudgetView second = budgetService.get(TEST_USER, "2025-10");
        assertEquals(0, new BigDecimal("3500.00").compareTo(second.amount()));
        assertEquals(1L, rowCount(TEST_USER, LocalDate.of(2025, 10, 1)),
            "重复设置应该覆盖同一行，而不是插出第二条");
    }

    // 月份存成当月 1 号，不是各天各一条
    @Test
    void savesMonthOnFirstDay() {
        budgetService.save(TEST_USER, "2025-10", new BudgetSaveRequest(new BigDecimal("100.00")));

        assertNotNull(budgetsMapper.findAmount(TEST_USER, LocalDate.of(2025, 10, 1)));
        assertNull(budgetsMapper.findAmount(TEST_USER, LocalDate.of(2025, 10, 15)));
    }

    // 两个用户在同一个月份互不影响
    @Test
    void differentUsersDoNotShareBudget() {
        budgetService.save(TEST_USER, "2025-10", new BudgetSaveRequest(new BigDecimal("100.00")));
        budgetService.save(920002L, "2025-10", new BudgetSaveRequest(new BigDecimal("999.00")));

        assertEquals(0, new BigDecimal("100.00").compareTo(budgetService.get(TEST_USER, "2025-10").amount()));
        assertEquals(0, new BigDecimal("999.00").compareTo(budgetService.get(920002L, "2025-10").amount()));
    }

    // 月份格式不对：400 而不是 500
    @Test
    void invalidMonthReturns400() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> budgetService.get(TEST_USER, "2025-13"));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());

        ResponseStatusException ex2 = assertThrows(ResponseStatusException.class,
            () -> budgetService.save(TEST_USER, "2025-1", new BudgetSaveRequest(new BigDecimal("10.00"))));
        assertEquals(HttpStatus.BAD_REQUEST, ex2.getStatusCode());
    }

    // month 为 null 也要回 400（parse 捕获了 NullPointerException）
    @Test
    void nullMonthReturns400() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> budgetService.get(TEST_USER, null));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }
}
