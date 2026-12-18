package com.load.dailyledger.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.load.dailyledger.domain.Categories;
import com.load.dailyledger.domain.Expenses;
import com.load.dailyledger.mapper.CategoriesMapper;
import com.load.dailyledger.mapper.ExpensesMapper;
import com.load.dailyledger.vo.ExpenseView;
import com.load.dailyledger.vo.PageResult;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

// 按月分页查询的测试，每个用例在事务里跑，结束自动回滚
@SpringBootTest
@Transactional
class ExpensePageQueryTest {

    // 测试专用用户，避免和手工验证的真实账号互相干扰
    private static final Long TEST_USER = 900001L;

    @Autowired
    private ExpenseService expenseService;

    @Autowired
    private ExpensesMapper expensesMapper;

    @Autowired
    private CategoriesMapper categoriesMapper;

    // 取系统分类“餐饮”的 id
    private Long foodId() {
        Categories c = categoriesMapper.selectOne(new LambdaQueryWrapper<Categories>()
                .eq(Categories::getName, "餐饮")
                .eq(Categories::getUserId, 0L));
        assertNotNull(c, "seed 里应该有分类：餐饮");
        return c.getId();
    }

    // 插一条流水，deletedAt 传 null 表示未删除
    private void insert(Long categoryId, String amount, LocalDate date, LocalDateTime deletedAt) {
        Expenses e = new Expenses();
        e.setUserId(TEST_USER);
        e.setCategoryId(categoryId);
        e.setAmount(new BigDecimal(amount));
        e.setExpenseDate(date);
        e.setNote("");
        e.setDeletedAt(deletedAt);
        expensesMapper.insert(e);
    }

    // 验证只取本月、日期倒序、分页切分正确（9/30 和 11/1 两条不该出现）
    @Test
    void pagesByMonthInDescendingDateOrder() {
        Long food = foodId();
        insert(food, "10.00", LocalDate.of(2026, 10, 1), null);
        insert(food, "20.00", LocalDate.of(2026, 10, 15), null);
        insert(food, "30.00", LocalDate.of(2026, 10, 31), null);
        insert(food, "99.00", LocalDate.of(2026, 9, 30), null);
        insert(food, "98.00", LocalDate.of(2026, 11, 1), null);

        PageResult<ExpenseView> first = expenseService.listOfMonth(TEST_USER, "2026-10",null ,1, 2);

        assertEquals(3, first.total());
        assertEquals(2, first.pages());
        assertEquals(2, first.records().size());
        assertEquals(0, new BigDecimal("30.00").compareTo(first.records().get(0).amount()));
        assertEquals(0, new BigDecimal("20.00").compareTo(first.records().get(1).amount()));

        PageResult<ExpenseView> second = expenseService.listOfMonth(TEST_USER, "2026-10",null, 2, 2);
        assertEquals(1, second.records().size());
        assertEquals(0, new BigDecimal("10.00").compareTo(second.records().get(0).amount()));
    }

    // 验证软删除的流水既不出现在列表里，也不算进总条数
    @Test
    void deletedExpensesAreExcludedFromTotal() {
        Long food = foodId();
        insert(food, "50.00", LocalDate.of(2026, 10, 5), null);
        insert(food, "70.00", LocalDate.of(2026, 10, 6), LocalDateTime.now());

        PageResult<ExpenseView> result = expenseService.listOfMonth(TEST_USER, "2026-10",null, 1, 10);

        assertEquals(1, result.total());
        assertEquals(1, result.records().size());
    }

    // 验证非法月份返回 400，而不是让解析异常冒成 500
    @Test
    void invalidMonthThrowsBadRequest() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> expenseService.listOfMonth(TEST_USER, "2026-13",null, 1, 10));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    // 按分类筛选：只返回该分类的流水，total 也按分类算
    @Test
    void filtersByCategory() {
        Categories transport = categoriesMapper.selectOne(new LambdaQueryWrapper<Categories>()
            .eq(Categories::getName, "交通").eq(Categories::getUserId, 0L));
        assertNotNull(transport, "seed 里应该有分类：交通");

        insert(foodId(), "10.00", LocalDate.of(2026, 10, 1), null);
        insert(transport.getId(), "20.00", LocalDate.of(2026, 10, 2), null);

        PageResult<ExpenseView> filtered =
            expenseService.listOfMonth(TEST_USER, "2026-10", transport.getId(), 1, 10);

        assertEquals(1, filtered.total());
        assertEquals(1, filtered.records().size());
        assertEquals(transport.getId(), filtered.records().get(0).categoryId());
        assertEquals(0, new BigDecimal("20.00").compareTo(filtered.records().get(0).amount()));
    }
}
