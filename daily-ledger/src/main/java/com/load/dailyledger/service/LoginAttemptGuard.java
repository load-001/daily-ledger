package com.load.dailyledger.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

// 登录失败计数：固定窗口，只信任 Redis，挂了就放行
@Slf4j
@Component
public class LoginAttemptGuard {

    private static final int MAX_FAILS = 5;
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private static final String PREFIX = "ledger:auth:fail:";

    private final StringRedisTemplate redisTemplate;

    public LoginAttemptGuard(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    // email 已转小写，拼在 key 里不会出现大小写两份计数
    private String key(String email, String ip) {
        return PREFIX + email + ":" + ip;
    }

    // 已经超限就不必再验密码，省得Bcrypt和一次查库
    public boolean isBlocked(String email, String ip) {
        try {
            String value = redisTemplate.opsForValue().get(key(email, ip));
            return value != null && Integer.parseInt(value) >= MAX_FAILS;
        } catch (Exception e) {
            log.warn("读取登录失败计数失败，放行: {}", e.getMessage());
            return false;
        }
    }

    // 只在第一次失败时设过期，避免滑动窗口永远不归零
    public void onFailure(String email, String ip) {
        try {
            Long count = redisTemplate.opsForValue().increment(key(email, ip));
            if (count != null && count == 1L) {
                redisTemplate.expire(key(email, ip), WINDOW);
            }
        } catch (Exception e) {
            log.warn("写入登录失败计数失败: {}", e.getMessage());
        }
    }

    // 登录成功清零，避免白天手滑几次夜里被锁
    public void onSuccess(String email, String ip) {
        try {
            redisTemplate.delete(key(email, ip));
        } catch (Exception e) {
            log.warn("清除登录失败计数失败: {}", e.getMessage());
        }
    }
}
