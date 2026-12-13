package com.seven11.common.ratelimit;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SlidingWindowLuaLimiterTest {

    @Mock private StringRedisTemplate redis;

    @Test
    void allowsRequestWhenLuaReturnsAllowed() {
        SlidingWindowLuaLimiter limiter = new SlidingWindowLuaLimiter(redis, true, new SimpleMeterRegistry());
        when(redis.execute(any(RedisScript.class), anyList(), any(), any(), any(), any()))
                .thenReturn(List.of(1L, 59L, 0L));

        RateLimitResult result = limiter.check("apikey:rzp_1", 60, 60);

        assertTrue(result.isAllowed());
        assertEquals(59, result.remaining());
        assertEquals(0, result.retryAfterSeconds());
    }

    @Test
    void declinesWithRetryAfterWhenLimitExceeded() {
        SlidingWindowLuaLimiter limiter = new SlidingWindowLuaLimiter(redis, true, new SimpleMeterRegistry());
        when(redis.execute(any(RedisScript.class), anyList(), any(), any(), any(), any()))
                .thenReturn(List.of(0L, 0L, 12L));

        RateLimitResult result = limiter.check("apikey:rzp_1", 60, 60);

        assertFalse(result.isAllowed());
        assertEquals(0, result.remaining());
        assertEquals(12, result.retryAfterSeconds());
    }

    @Test
    void failsClosedWhenFailOpenIsFalseAndRedisErrors() {
        SlidingWindowLuaLimiter limiter = new SlidingWindowLuaLimiter(redis, false, new SimpleMeterRegistry());
        when(redis.execute(any(RedisScript.class), anyList(), any(), any(), any(), any()))
                .thenThrow(new QueryTimeoutException("Redis down"));

        RateLimitResult result = limiter.check("apikey:rzp_1", 60, 60);

        assertFalse(result.isAllowed());
        assertEquals(60, result.retryAfterSeconds());
    }
}
