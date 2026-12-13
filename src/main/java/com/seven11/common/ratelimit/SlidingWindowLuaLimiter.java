package com.seven11.common.ratelimit;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Slf4j
@Component
@ConditionalOnProperty(name = "app.rate-limit.method", havingValue = "sliding-lua")
public class SlidingWindowLuaLimiter implements RateLimiter {

    private final StringRedisTemplate redis;
    private final boolean failOpen;
    private final Counter allowedCounter;
    private final Counter deniedCounter;
    private final Counter errorCounter;
    private final Timer latencyTimer;

    public SlidingWindowLuaLimiter(
            StringRedisTemplate redis,
            @Value("${app.rate-limit.fail-open:true}") boolean failOpen,
            MeterRegistry registry) {
        this.redis = redis;
        this.failOpen = failOpen;
        this.allowedCounter = Counter.builder("rate_limiter.requests")
                .tag("result", "allowed").register(registry);
        this.deniedCounter = Counter.builder("rate_limiter.requests")
                .tag("result", "denied").register(registry);
        this.errorCounter = Counter.builder("rate_limiter.requests")
                .tag("result", "error").register(registry);
        this.latencyTimer = Timer.builder("rate_limiter.latency")
                .register(registry);
    }

    private static final String SLIDING_WINDOW_LUA = """
            local key      = KEYS[1]
            local windowMs = tonumber(ARGV[1])
            local limit    = tonumber(ARGV[2])
            local ttl      = tonumber(ARGV[3])
            local member   = ARGV[4]

            local t     = redis.call('TIME')
            local now   = tonumber(t[1]) * 1000 + math.floor(tonumber(t[2]) / 1000)
            local floor = now - windowMs

            redis.call('ZREMRANGEBYSCORE', key, '-inf', floor)
            local count = redis.call('ZCARD', key)

            if count >= limit then
                local oldest = redis.call('ZRANGE', key, 0, 0, 'WITHSCORES')
                local retryAfter = 1
                if #oldest > 0 then
                    local oldestScore = tonumber(oldest[2])
                    retryAfter = math.max(1, math.ceil((oldestScore + windowMs - now) / 1000))
                end
                return {0, 0, retryAfter}
            end

            redis.call('ZADD', key, now, member)
            redis.call('EXPIRE', key, ttl)

            local remaining = limit - count - 1
            return {1, remaining, 0}
            """;

    @SuppressWarnings("unchecked")
    private static final RedisScript<List<Long>> SCRIPT =
            RedisScript.of(SLIDING_WINDOW_LUA, (Class<List<Long>>) (Class<?>) List.class);

    @Override
    public RateLimitResult check(String key, int maxReqAllowed, int windowSeconds) {
        return latencyTimer.record(() -> doCheck(key, maxReqAllowed, windowSeconds));
    }

    private RateLimitResult doCheck(String key, int maxReqAllowed, int windowSeconds) {
        if (maxReqAllowed <= 0 || windowSeconds <= 0) {
            throw new IllegalArgumentException("maxRequests and windowSeconds must be > 0");
        }

        try {
            String member = UUID.randomUUID().toString();
            List<Long> result = redis.execute(
                    SCRIPT,
                    List.of("ratelimit:sliding:{" + key + "}"),
                    String.valueOf(windowSeconds * 1000L),
                    String.valueOf(maxReqAllowed),
                    String.valueOf(windowSeconds + 1),
                    member
            );

            if (result == null || result.size() < 3) {
                log.warn("Rate limiter got empty result for key={}", key);
                return onRedisFailure(maxReqAllowed, windowSeconds);
            }

            boolean allowed = ((Number) result.get(0)).longValue() == 1L;
            int remaining = ((Number) result.get(1)).intValue();
            int retryAfterSec = ((Number) result.get(2)).intValue();

            if (allowed) {
                allowedCounter.increment();
                return RateLimitResult.allowed(remaining);
            }
            deniedCounter.increment();
            return RateLimitResult.declined(retryAfterSec);
        } catch (DataAccessException e) {
            log.warn("Rate limiter unavailable for key={}", key, e);
            return onRedisFailure(maxReqAllowed, windowSeconds);
        }
    }

    private RateLimitResult onRedisFailure(int maxRequests, int windowSeconds) {
        errorCounter.increment();
        return failOpen
                ? RateLimitResult.allowed(maxRequests)
                : RateLimitResult.declined(windowSeconds);
    }
}
