package com.load.dailyledger.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.load.dailyledger.vo.TodaySummary;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDate;
import java.util.Optional;

// 今日汇总的读写缓存：挂了只降级，不影响主流程
@Slf4j
@Component
public class SummaryCache {

    private static final Duration TTL = Duration.ofMinutes(10);
    private static final String PREFIX = "ledger:summary:daily:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper json;

    public SummaryCache(StringRedisTemplate redisTemplate, ObjectMapper json) {
        this.redisTemplate = redisTemplate;
        this.json = json;
    }

    private String key(Long userId, LocalDate date) {
        return PREFIX + userId + ":" + date;
    }

    // 命中返回缓存，未命中或缓存故障都返回 empty，让调用方回源
    public Optional<TodaySummary> get(Long userId, LocalDate date) {
        try {
            String value = redisTemplate.opsForValue().get(key(userId, date));
            return value == null ? Optional.empty()
                : Optional.of(json.readValue(value, TodaySummary.class));
        } catch (Exception e) {
            log.warn("读取今日汇总缓存失败，回源数据库: {}", e.getMessage());
            return Optional.empty();
        }
    }

    public void put(Long userId, LocalDate date, TodaySummary summary) {
        try {
            redisTemplate.opsForValue().set(key(userId, date), json.writeValueAsString(summary), TTL);
        } catch (Exception e) {
            log.warn("写入今日汇总缓存失败: {}", e.getMessage());
        }
    }

    // 写操作后调用；失败只记日志，因为数据已经落库，最坏是缓存旧 10 分钟
    public void evict(Long userId, LocalDate date) {
        try {
            redisTemplate.delete(key(userId, date));
        } catch (Exception e) {
            log.warn("删除今日汇总缓存失败: {}", e.getMessage());
        }
    }
}
