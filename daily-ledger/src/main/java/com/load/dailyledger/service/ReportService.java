package com.load.dailyledger.service;

import com.load.dailyledger.mapper.BudgetsMapper;
import com.load.dailyledger.mapper.ExpensesMapper;
import com.load.dailyledger.vo.CategoryShare;
import com.load.dailyledger.vo.CategoryTotal;
import com.load.dailyledger.vo.DailyAmount;
import com.load.dailyledger.vo.MonthlyReport;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.Year;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

// 月报：多维度统计，四条查询共享一个只读快照
@Service
public class ReportService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final ExpensesMapper expensesMapper;
    private final BudgetsMapper budgetsMapper;
    private final ZoneId zone;
    private final SummaryCache redisTemplate;

    public ReportService(ExpensesMapper expensesMapper,
                         BudgetsMapper budgetsMapper,
                         SummaryCache redisTemplate,
                         @Value("${app.zone:Asia/Shanghai}") String zone) {
        this.expensesMapper = expensesMapper;
        this.budgetsMapper = budgetsMapper;
        this.zone = ZoneId.of(zone);
        this.redisTemplate = redisTemplate;
    }

    // readOnly 让四条查询落在同一个 RR 快照里，避免报表内部数字打架
    @Transactional(readOnly = true)
    public MonthlyReport monthly(Long userId, String month) {
        YearMonth ym;
        try {
            ym = (month == null || month.isBlank()) ? YearMonth.now(zone) : YearMonth.parse(month);
        } catch (DateTimeParseException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "month 格式应为 yyyy-MM");
        }

        if (ym.isAfter(YearMonth.now(zone))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不能查询未来的月份");
        }

        LocalDate start = ym.atDay(1);
        LocalDate endExclusive = start.plusMonths(1);
        LocalDate prevStart = start.minusMonths(1);

        Optional<MonthlyReport> cached = redisTemplate.getMonthly(userId, ym);
        if (cached.isPresent()) {
            return cached.get();
        }

        BigDecimal total = expensesMapper.sumInRange(userId, start, endExclusive);
        int count = (int) expensesMapper.countOfMonth(userId, start, endExclusive);
        BigDecimal lastMonthTotal = expensesMapper.sumInRange(userId, prevStart, start);

        List<CategoryTotal> rows = expensesMapper.sumByCategoryInRange(userId, start, endExclusive);
        List<CategoryShare> byCategory = rows.stream()
            .map(r -> new CategoryShare(r.categoryId(), r.name(), r.icon(),
                r.totalAmount(), r.expenseCount(), percentOf(r.totalAmount(), total)))
            .toList();

        List<DailyAmount> rowsByDay = expensesMapper.sumByDayInRange(userId, start, endExclusive);
        DailyAmount maxDay = expensesMapper.maxDayInRange(userId, start, endExclusive);
        List<DailyAmount> dailyTrend = fillDays(rowsByDay, ym, start);

        BigDecimal budget = budgetsMapper.findAmount(userId, start);
        MonthlyReport report = new MonthlyReport(
            ym.toString(),
            total,
            count,
            byCategory,
            budget,
            percentOf(total, budget),
            lastMonthTotal,
            momPercent(total, lastMonthTotal),
            dailyAverage(total, ym),
            dailyTrend,
            maxDay);

        redisTemplate.putMonthly(userId, ym, report);
        return report;
    }

    // part / whole 的百分比，两位小数；whole 为 0 或 null 时返回 null，避免除零
    private BigDecimal percentOf(BigDecimal part, BigDecimal whole) {
        if (whole == null || whole.signum() == 0) {
            return null;
        }
        return part.multiply(HUNDRED).divide(whole, 2, RoundingMode.HALF_UP);
    }

    // 环比：上月为 0 时无法计算，返回 null
    private BigDecimal momPercent(BigDecimal current, BigDecimal last) {
        if (last == null || last.signum() == 0) {
            return null;
        }
        return current.subtract(last).multiply(HUNDRED).divide(last, 2, RoundingMode.HALF_UP);
    }

    // 日均：当月按已过天数算，历史月按整月天数算
    private BigDecimal dailyAverage(BigDecimal total, YearMonth ym) {
        int days = ym.equals(YearMonth.now(zone))
            ? LocalDate.now(zone).getDayOfMonth()
            : ym.lengthOfMonth();
        return total.divide(BigDecimal.valueOf(days), 2, RoundingMode.HALF_UP);
    }



    // 把稀疏的按天结果补齐成连续的日序列；当前月补到今天，历史月补到月底
    private List<DailyAmount> fillDays(List<DailyAmount> rows, YearMonth ym, LocalDate start) {
        LocalDate last = ym.equals(YearMonth.now(zone)) ? LocalDate.now(zone) : ym.atEndOfMonth();
        Map<LocalDate, BigDecimal> byDay = rows.stream()
            .collect(Collectors.toMap(DailyAmount::date, DailyAmount::amount));
        List<DailyAmount> trend = new ArrayList<>();
        for (LocalDate d = start; !d.isAfter(last); d = d.plusDays(1)) {
            trend.add(new DailyAmount(d, byDay.getOrDefault(d, BigDecimal.ZERO)));
        }
        return trend;
    }
}


