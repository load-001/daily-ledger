package com.load.dailyledger.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.load.dailyledger.domain.Categories;
import com.load.dailyledger.domain.Expenses;
import com.load.dailyledger.dto.BudgetSaveRequest;
import com.load.dailyledger.dto.ExpenseCreateRequest;
import com.load.dailyledger.mapper.CategoriesMapper;
import com.load.dailyledger.mapper.ExpensesMapper;
import com.load.dailyledger.vo.ExpenseView;
import com.load.dailyledger.vo.MonthlyReport;
import com.load.dailyledger.vo.TodaySummary;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

// 缓存行为测试：命中、写后失效（日汇总/月报/跨日期）
@SpringBootTest
@Transactional
class CacheBehaviorTest {

    private static final Long USER = 940001L;
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final LocalDate TODAY = LocalDate.now(ZONE);
    private static final LocalDate YESTERDAY = TODAY.minusDays(1);
    private static final YearMonth THIS_MONTH = YearMonth.from(TODAY);

    @Autowired
    private ExpenseService expenseService;

    @Autowired
    private ReportService reportService;

    @Autowired
    private BudgetService budgetService;

    @Autowired
    private SummaryCache cache;

    @Autowired
    private ExpensesMapper expensesMapper;

    @Autowired
    private CategoriesMapper categoriesMapper;

    // 事务回滚不了 Redis，测试前后都要清
    @BeforeEach
    @AfterEach
    void clearCaches() {
        cache.evict(USER, TODAY);
        cache.evict(USER, YESTERDAY);
        cache.evictMonthly(USER, THIS_MONTH);
    }

    private Long foodId() {
        Categories c = categoriesMapper.selectOne(new LambdaQueryWrapper<Categories>()
                .eq(Categories::getName, "餐饮")
                .eq(Categories::getUserId, 0L));
        assertNotNull(c, "seed 里应该有分类：餐饮");
        return c.getId();
    }

    private ExpenseCreateRequest request(String amount, LocalDate date, String note) {
        return new ExpenseCreateRequest(new BigDecimal(amount), foodId(), date, note);
    }

    // 绕过 service 直接写库，制造“库变了、缓存没变”的场景
    private void insertRaw(String amount, LocalDate date) {
        Expenses e = new Expenses();
        e.setUserId(USER);
        e.setCategoryId(foodId());
        e.setAmount(new BigDecimal(amount));
        e.setExpenseDate(date);
        e.setNote("");
        expensesMapper.insert(e);
    }

    @Test
    void todayUsesCacheAndCreateEvictsIt() {
        expenseService.today(USER);
        assertTrue(cache.get(USER, TODAY).isPresent(), "第一次 today 之后应写入缓存");

        insertRaw("50.00", TODAY);
        assertEquals(0, expenseService.today(USER).total().signum(),
            "命中缓存时看不到绕过 service 写入的数据");

        expenseService.create(USER, request("20.00", TODAY, "via-service"));
        assertTrue(cache.get(USER, TODAY).isEmpty(), "create 之后今天的缓存应被删");

        TodaySummary fresh = expenseService.today(USER);
        assertEquals(0, new BigDecimal("70.00").compareTo(fresh.total()));
        assertEquals(2, fresh.count());
    }

    @Test
    void updateEvictsOldAndNewDateCaches() {
        ExpenseView created = expenseService.create(USER, request("30.00", TODAY, "move"));
        expenseService.today(USER);   // 把今天写进缓存
        cache.put(USER, YESTERDAY, new TodaySummary(YESTERDAY, BigDecimal.ZERO, 0, List.of()));

        expenseService.update(USER, created.id(), request("30.00", YESTERDAY, "move"));

        assertTrue(cache.get(USER, TODAY).isEmpty(), "旧日期缓存要删");
        assertTrue(cache.get(USER, YESTERDAY).isEmpty(), "新日期缓存也要删");
        assertEquals(0, expenseService.today(USER).total().signum(), "今天已没有这笔");
    }

    @Test
    void expenseCreateEvictsMonthlyCache() {
        reportService.monthly(USER, THIS_MONTH.toString());
        assertTrue(cache.getMonthly(USER, THIS_MONTH).isPresent());

        expenseService.create(USER, request("1.00", TODAY, "x"));

        assertTrue(cache.getMonthly(USER, THIS_MONTH).isEmpty(), "记一笔后月报缓存应被删");
    }

    @Test
    void budgetSaveEvictsMonthlyCache() {
        reportService.monthly(USER, THIS_MONTH.toString());
        assertTrue(cache.getMonthly(USER, THIS_MONTH).isPresent());

        budgetService.save(USER, THIS_MONTH.toString(),
            new BudgetSaveRequest(new BigDecimal("1000.00")));

        assertTrue(cache.getMonthly(USER, THIS_MONTH).isEmpty(), "改预算后月报缓存应被删");
        MonthlyReport report = reportService.monthly(USER, THIS_MONTH.toString());
        assertEquals(0, new BigDecimal("1000.00").compareTo(report.budgetAmount()));
    }
}
