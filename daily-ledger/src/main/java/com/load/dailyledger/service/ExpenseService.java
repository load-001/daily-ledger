package com.load.dailyledger.service;

import com.load.dailyledger.domain.Categories;
import com.load.dailyledger.domain.Expenses;
import com.load.dailyledger.dto.ExpenseCreateRequest;
import com.load.dailyledger.mapper.CategoriesMapper;
import com.load.dailyledger.mapper.ExpensesMapper;
import com.load.dailyledger.vo.CategoryTotal;
import com.load.dailyledger.vo.ExpenseView;
import com.load.dailyledger.vo.PageResult;
import com.load.dailyledger.vo.TodaySummary;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;

// 支出业务：记账、今日汇总、按月分页查询
@Service
public class ExpenseService {

    private final ExpensesMapper expensesMapper;
    private final CategoriesMapper categoriesMapper;
    private final ZoneId zone;
    private final SummaryCache cache;

    public ExpenseService(ExpensesMapper expensesMapper,
                          CategoriesMapper categoriesMapper,
                          SummaryCache cache,
                          @Value("${app.zone:Asia/Shanghai}") String zone) {
        this.expensesMapper = expensesMapper;
        this.categoriesMapper = categoriesMapper;
        this.zone = ZoneId.of(zone);
        this.cache = cache;
    }

    // 记一笔：校验分类是系统公共分类或当前用户自己的，再落库并返回视图
    public ExpenseView create(Long userId, ExpenseCreateRequest req) {
        Categories category = categoriesMapper.findOwned(req.categoryId(), userId);
        if (category == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "分类不存在");
        }

        Expenses expense = new Expenses();
        expense.setUserId(userId);
        expense.setCategoryId(category.getId());
        expense.setAmount(req.amount());
        expense.setExpenseDate(req.expenseDate());
        expense.setNote(req.note() == null ? "" : req.note());
        expensesMapper.insert(expense);
        cache.evictMonthly(userId, YearMonth.from(expense.getExpenseDate()));
        cache.evict(userId, expense.getExpenseDate());

        return new ExpenseView(expense.getId(),
                expense.getAmount(),
                category.getId(),
                category.getName(),
                category.getIcon(),
                expense.getExpenseDate(),
                expense.getNote());
    }

    // 今日汇总：先看缓存，未命中再查库并写回
    public TodaySummary today(Long userId) {
        LocalDate today = LocalDate.now(zone);

        Optional<TodaySummary> cached = cache.get(userId, today);
        if (cached.isPresent()) {
            return cached.get();
        }

        List<CategoryTotal> rows = expensesMapper.sumByCategory(userId, today);
        BigDecimal total = rows.stream().map(CategoryTotal::totalAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        int count = rows.stream().mapToInt(CategoryTotal::expenseCount).sum();
        TodaySummary summary = new TodaySummary(today, total, count, rows);

        cache.put(userId, today, summary);
        return summary;
    }

    /*
     * 按月分页查流水。
     * month 形如 2026-10，page 从 1 开始，size 取 1~100。
     * 日期区间用左闭右开，保证 expense_date 上的索引能生效。
     */
    public PageResult<ExpenseView> listOfMonth(Long userId, String month, Long categoryId , int page, int size) {

        // 不传 month 就查当前月，时区和 today() 保持一致
        String m = (month == null || month.isBlank()) ? YearMonth.now(zone).toString() : month;

        YearMonth ym;
        try {
            ym = YearMonth.parse(m);
        } catch (DateTimeParseException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "month 格式应为 yyyy-MM(月份：1-12)");
        }

        if (ym.isAfter(YearMonth.now(zone))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不能查询未来的月份");
        }

        if (page < 1 || size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "分页参数不合法");
        }

        LocalDate start = ym.atDay(1);
        LocalDate endExclusive = start.plusMonths(1);

        long total = expensesMapper.countOfMonth(userId, start, endExclusive,categoryId);
        List<ExpenseView> records = total == 0
            ? List.of()
            : expensesMapper.pageOfMonth(userId, start, endExclusive, categoryId , size, (long) (page - 1) * size);

        return PageResult.of(records, total, page, size);
    }

    // 改一笔：先确认分类可用，再靠 UPDATE 的 WHERE 完成归属校验
    public ExpenseView update(Long userId, Long id, ExpenseCreateRequest req) {
        ExpenseView old = expensesMapper.findView(id, userId);
        if (old == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "流水不存在");
        }

        Categories category = categoriesMapper.findOwned(req.categoryId(), userId);
        if (category == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "分类不存在");
        }

        int rows = expensesMapper.updateOwned(id, userId, req.amount(), category.getId(),
            req.expenseDate(), req.note() == null ? "" : req.note());
        if (rows == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "流水不存在");
        }

        // 日期可能变了，旧日期和新日期都要失效
        cache.evict(userId, old.expenseDate());
        cache.evict(userId, req.expenseDate());

        cache.evictMonthly(userId, YearMonth.from(old.expenseDate()));
        cache.evictMonthly(userId, YearMonth.from(req.expenseDate()));

        return expensesMapper.findView(id, userId);
    }

    // 删一笔：软删除，重复删也返回 404
    public void remove(Long userId, Long id) {
        ExpenseView old = expensesMapper.findView(id, userId);
        if (old == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "流水不存在");
        }
        expensesMapper.softDelete(id, userId);
        cache.evictMonthly(userId, YearMonth.from(old.expenseDate()));
        cache.evict(userId, old.expenseDate());
    }
}
