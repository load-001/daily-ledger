package com.load.dailyledger.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.load.dailyledger.domain.Categories;
import com.load.dailyledger.domain.Expenses;
import com.load.dailyledger.mapper.BudgetsMapper;
import com.load.dailyledger.mapper.CategoriesMapper;
import com.load.dailyledger.mapper.ExpensesMapper;
import com.load.dailyledger.vo.CategoryShare;
import com.load.dailyledger.vo.DailyAmount;
import com.load.dailyledger.vo.MonthlyReport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

// 月报测试：对着手算的数字断言总额、占比、趋势、平均、最大支出日
@SpringBootTest
@Transactional
class ReportServiceTest {

    private static final Long TEST_USER = 910001L;
    private static final YearMonth MONTH = YearMonth.of(2025, 10);
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    @Autowired
    private ReportService reportService;

    @Autowired
    private SummaryCache summaryCache;

    @Autowired
    private ExpensesMapper expensesMapper;

    @Autowired
    private CategoriesMapper categoriesMapper;

    @Autowired
    private BudgetsMapper budgetsMapper;

    // 缓存不在事务里，测试前后都要清，否则第二次跑会命中上次的月报
    @BeforeEach
    @AfterEach
    void clearMonthlyCache() {
        summaryCache.evictMonthly(TEST_USER, MONTH);
        summaryCache.evictMonthly(TEST_USER, YearMonth.now(ZONE));
    }

    private Long categoryId(String name) {
        Categories c = categoriesMapper.selectOne(new LambdaQueryWrapper<Categories>()
                .eq(Categories::getName, name)
                .eq(Categories::getUserId, 0L));
        assertNotNull(c, "seed 里应该有分类：" + name);
        return c.getId();
    }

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

    @Test
    void aggregatesMonthAndComputesDerivedFigures() {
        Long food = categoryId("餐饮");
        Long transport = categoryId("交通");

        insert(food, "60.00", LocalDate.of(2025, 10, 1), null);
        insert(food, "40.00", LocalDate.of(2025, 10, 15), null);
        insert(transport, "50.00", LocalDate.of(2025, 10, 15), null);
        insert(food, "30.00", LocalDate.of(2025, 9, 20), null);                    // 上月
        insert(food, "999.00", LocalDate.of(2025, 10, 3), LocalDateTime.now());  // 已软删
        insert(food, "500.00", LocalDate.of(2025, 11, 1), null);                 // 下月
        budgetsMapper.upsert(TEST_USER, MONTH.atDay(1), new BigDecimal("300.00"));

        MonthlyReport r = reportService.monthly(TEST_USER, "2025-10");

        assertEquals("2025-10", r.month());
        assertEquals(0, new BigDecimal("150.00").compareTo(r.total()));
        assertEquals(3, r.count());
        assertEquals(0, new BigDecimal("300.00").compareTo(r.budgetAmount()));
        assertEquals(0, new BigDecimal("50.00").compareTo(r.budgetUsedPercent()));
        assertEquals(0, new BigDecimal("30.00").compareTo(r.lastMonthTotal()));
        assertEquals(0, new BigDecimal("400.00").compareTo(r.momPercent()));
        assertEquals(0, new BigDecimal("4.84").compareTo(r.dailyAverage()));

        assertEquals(2, r.byCategory().size());
        CategoryShare foodShare = r.byCategory().get(0);
        assertEquals("餐饮", foodShare.name());
        assertEquals(0, new BigDecimal("100.00").compareTo(foodShare.amount()));
        assertEquals(2, foodShare.count());
        assertEquals(0, new BigDecimal("66.67").compareTo(foodShare.percent()));
        assertEquals(0, new BigDecimal("50.00").compareTo(r.byCategory().get(1).amount()));
        assertEquals(0, new BigDecimal("33.33").compareTo(r.byCategory().get(1).percent()));

        List<DailyAmount> trend = r.dailyTrend();
        assertEquals(31, trend.size());
        assertEquals(0, new BigDecimal("60.00").compareTo(trend.get(0).amount()));
        assertEquals(0, BigDecimal.ZERO.compareTo(trend.get(1).amount()));
        assertEquals(0, new BigDecimal("90.00").compareTo(trend.get(14).amount()));

        BigDecimal trendSum = trend.stream()
            .map(DailyAmount::amount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, r.total().compareTo(trendSum));

        assertNotNull(r.maxDay());
        assertEquals(LocalDate.of(2025, 10, 15), r.maxDay().date());
        assertEquals(0, new BigDecimal("90.00").compareTo(r.maxDay().amount()));
    }

    @Test
    void emptyMonthGivesZeroesAndNulls() {
        MonthlyReport r = reportService.monthly(TEST_USER, "2025-10");

        assertEquals(0, BigDecimal.ZERO.compareTo(r.total()));
        assertEquals(0, r.count());
        assertTrue(r.byCategory().isEmpty());
        assertNull(r.budgetAmount());
        assertNull(r.budgetUsedPercent());
        assertEquals(0, BigDecimal.ZERO.compareTo(r.lastMonthTotal()));
        assertNull(r.momPercent());
        assertEquals(0, BigDecimal.ZERO.compareTo(r.dailyAverage()));
        assertEquals(31, r.dailyTrend().size());
        assertTrue(r.dailyTrend().stream().allMatch(d -> d.amount().signum() == 0));
        assertNull(r.maxDay());
    }

    @Test
    void maxDayTieTakesEarliestDate() {
        Long food = categoryId("餐饮");
        insert(food, "20.00", LocalDate.of(2025, 10, 1), null);
        insert(food, "40.00", LocalDate.of(2025, 10, 3), null);
        insert(food, "40.00", LocalDate.of(2025, 10, 10), null);

        MonthlyReport r = reportService.monthly(TEST_USER, "2025-10");

        assertNotNull(r.maxDay());
        assertEquals(LocalDate.of(2025, 10, 3), r.maxDay().date());
        assertEquals(0, new BigDecimal("40.00").compareTo(r.maxDay().amount()));
    }

    @Test
    void zeroBudgetGivesNullUsedPercent() {
        Long food = categoryId("餐饮");
        insert(food, "10.00", LocalDate.of(2025, 10, 1), null);
        budgetsMapper.upsert(TEST_USER, MONTH.atDay(1), BigDecimal.ZERO);

        MonthlyReport r = reportService.monthly(TEST_USER, "2025-10");

        assertNull(r.budgetUsedPercent());
    }

    @Test
    void currentMonthTrendStopsAtToday() {
        YearMonth current = YearMonth.now(ZONE);
        MonthlyReport r = reportService.monthly(TEST_USER, current.toString());

        List<DailyAmount> trend = r.dailyTrend();
        assertEquals(LocalDate.now(ZONE).getDayOfMonth(), trend.size());
        assertEquals(current.atDay(1), trend.get(0).date());
        assertEquals(LocalDate.now(ZONE), trend.get(trend.size() - 1).date());
    }

    @Test
    void futureMonthIsRejected() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> reportService.monthly(TEST_USER, YearMonth.now(ZONE).plusMonths(1).toString()));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }
}
