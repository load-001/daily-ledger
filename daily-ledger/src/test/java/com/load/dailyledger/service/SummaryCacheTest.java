package com.load.dailyledger.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.load.dailyledger.vo.MonthlyReport;
import com.load.dailyledger.vo.TodaySummary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

// 缓存组件单测：Redis 出问题时读要返回 empty，写/删不能把异常抛给业务
class SummaryCacheTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 17);
    private static final YearMonth MONTH = YearMonth.of(2026, 12);

    private StringRedisTemplate redis;
    private SummaryCache cache;

    @BeforeEach
    void setUp() {
        redis = mock(StringRedisTemplate.class);
        cache = new SummaryCache(redis, new ObjectMapper().findAndRegisterModules());
    }

    @Test
    void getFallsBackToEmptyWhenRedisThrows() {
        when(redis.opsForValue()).thenThrow(new RuntimeException("redis down"));

        assertTrue(cache.get(1L, DAY).isEmpty());
        assertTrue(cache.getMonthly(1L, MONTH).isEmpty());
    }

    @Test
    @SuppressWarnings("unchecked")
    void getFallsBackToEmptyWhenCachedJsonIsBroken() {
        ValueOperations<String, String> ops = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(ops);
        when(ops.get(anyString())).thenReturn("{not-json");

        assertTrue(cache.get(1L, DAY).isEmpty());
        assertTrue(cache.getMonthly(1L, MONTH).isEmpty());
    }

    @Test
    void putAndEvictDoNotThrowWhenRedisThrows() {
        when(redis.opsForValue()).thenThrow(new RuntimeException("redis down"));
        when(redis.delete(anyString())).thenThrow(new RuntimeException("redis down"));

        TodaySummary summary = new TodaySummary(DAY, BigDecimal.ZERO, 0, List.of());
        MonthlyReport report = new MonthlyReport("2026-12", BigDecimal.ZERO, 0, List.of(),
            BigDecimal.ZERO, null, BigDecimal.ZERO, null, BigDecimal.ZERO, List.of(), null);

        assertDoesNotThrow(() -> cache.put(1L, DAY, summary));
        assertDoesNotThrow(() -> cache.putMonthly(1L, MONTH, report));
        assertDoesNotThrow(() -> cache.evict(1L, DAY));
        assertDoesNotThrow(() -> cache.evictMonthly(1L, MONTH));
    }

    @Test
    @SuppressWarnings("unchecked")
    void putUsesExpectedKeyAndTenMinuteTtl() {
        ValueOperations<String, String> ops = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(ops);

        cache.put(1L, DAY, new TodaySummary(DAY, new BigDecimal("12.50"), 1, List.of()));

        verify(ops).set(eq("ledger:summary:daily:1:2026-12-17"), anyString(),
            eq(Duration.ofMinutes(10)));
    }
}
