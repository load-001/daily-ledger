package com.load.dailyledger.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

// 登录失败计数器的单测：阈值、只第一次设 TTL、成功清零、Redis 挂了放行
class LoginAttemptGuardTest {

    private static final String KEY = "ledger:auth:fail:a@test.com:1.2.3.4";

    private StringRedisTemplate redis;
    private ValueOperations<String, String> ops;
    private LoginAttemptGuard guard;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redis = mock(StringRedisTemplate.class);
        ops = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(ops);
        guard = new LoginAttemptGuard(redis);
    }

    @Test
    void isBlockedTrueAtFiveAndFalseBelow() {
        when(ops.get(KEY)).thenReturn("4");
        assertFalse(guard.isBlocked("a@test.com", "1.2.3.4"));
        when(ops.get(KEY)).thenReturn("5");
        assertTrue(guard.isBlocked("a@test.com", "1.2.3.4"));
    }

    @Test
    void redisFailureOnIsBlockedFailsOpen() {
        when(redis.opsForValue()).thenThrow(new RuntimeException("redis down"));
        assertFalse(guard.isBlocked("a@test.com", "1.2.3.4"));
    }

    @Test
    void firstFailureSetsTtlAndLaterFailuresDoNotResetIt() {
        when(ops.increment(KEY)).thenReturn(1L);
        guard.onFailure("a@test.com", "1.2.3.4");
        verify(redis).expire(KEY, Duration.ofMinutes(5));

        clearInvocations(redis);
        when(ops.increment(KEY)).thenReturn(2L);
        guard.onFailure("a@test.com", "1.2.3.4");
        verify(redis, never()).expire(anyString(), any(Duration.class));
    }

    @Test
    void onSuccessDeletesKey() {
        guard.onSuccess("a@test.com", "1.2.3.4");
        verify(redis).delete(KEY);
    }

    @Test
    void redisFailuresOnFailureAndSuccessDoNotThrow() {
        when(ops.increment(KEY)).thenThrow(new RuntimeException("redis down"));
        when(redis.delete(KEY)).thenThrow(new RuntimeException("redis down"));

        assertDoesNotThrow(() -> guard.onFailure("a@test.com", "1.2.3.4"));
        assertDoesNotThrow(() -> guard.onSuccess("a@test.com", "1.2.3.4"));
    }
}
