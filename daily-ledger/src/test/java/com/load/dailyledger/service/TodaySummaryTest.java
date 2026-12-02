package com.load.dailyledger.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.load.dailyledger.domain.Categories;
import com.load.dailyledger.domain.Expenses;
import com.load.dailyledger.mapper.CategoriesMapper;
import com.load.dailyledger.mapper.ExpensesMapper;
import com.load.dailyledger.vo.CategoryTotal;
import com.load.dailyledger.vo.TodaySummary;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class TodaySummaryTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    @Autowired
    private ExpenseService expenseService;

    @Autowired
    private ExpensesMapper expensesMapper;

    @Autowired
    private CategoriesMapper categoriesMapper;

    private Long categoryId(String name) {
        Categories c = categoriesMapper.selectOne(new LambdaQueryWrapper<Categories>()
                .eq(Categories::getName, name)
                .eq(Categories::getUserId, 0L));
        assertNotNull(c, "seed 里应该有分类：" + name);
        return c.getId();
    }

    private void insertExpense(Long userId, Long categoryId, String amount,
                               LocalDate date, LocalDateTime deletedAt) {
        Expenses e = new Expenses();
        e.setUserId(userId);
        e.setCategoryId(categoryId);
        e.setAmount(new BigDecimal(amount));
        e.setExpenseDate(date);
        e.setNote("");
        e.setDeletedAt(deletedAt);
        expensesMapper.insert(e);
    }

    @Test
    void todayCountsOnlyUndeletedExpensesOfToday() {
        LocalDate today = LocalDate.now(ZONE);
        Long food = categoryId("餐饮");
        Long transport = categoryId("交通");

        insertExpense(1L, food, "35.50", today, null);
        insertExpense(1L, transport, "12.30", today, null);
        insertExpense(1L, food, "100.00", today.minusDays(1), null);
        insertExpense(1L, food, "99.00", today, LocalDateTime.now());

        TodaySummary summary = expenseService.today(1L);

        assertEquals(today, summary.date());
        assertEquals(0, new BigDecimal("47.80").compareTo(summary.total()));
        assertEquals(2, summary.count());

        List<CategoryTotal> byCategory = summary.byCategory();
        assertEquals(2, byCategory.size());
        assertEquals("餐饮", byCategory.get(0).name());
        assertEquals(0, new BigDecimal("35.50").compareTo(byCategory.get(0).totalAmount()));
        assertEquals("交通", byCategory.get(1).name());
    }

    @Test
    void emptyDayReturnsZeroAndEmptyList() {
        TodaySummary summary = expenseService.today(987654L);

        assertEquals(0, BigDecimal.ZERO.compareTo(summary.total()));
        assertEquals(0, summary.count());
        assertNotNull(summary.byCategory());
        assertTrue(summary.byCategory().isEmpty());
    }
}
