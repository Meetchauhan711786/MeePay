package com.seven11.common.ratelimit;

import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component

@ConditionalOnProperty(name = "app.rate-limit.method", havingValue = "bucket",matchIfMissing = true)
public class TokenBucketRateLimiter implements RateLimiter {

    private final StringRedisTemplate redis;
    private final boolean failOpen;

    public TokenBucketRateLimiter(
            StringRedisTemplate redis,
            @Value("${app.rate-limit.fail-open:true}") boolean failOpen,
            MeterRegistry registry) {

        this.redis = redis;
        this.failOpen = failOpen;
    }

    private static final String TOKEN_BUCKET_LUA = """
            local key = KEYS[1]
            local capacity = tonumber(ARGV[1])
            local refillPerSec = tonumber(ARGV[2])
            local ttlSeconds = tonumber(ARGV[3])
                local t = redis.call('TIME')
                local nowMs = tonumber(t[1]) * 1000 + math.floor(tonumber(t[2]) / 1000)
                local data = redis.call('HMGET', key, 'tokens', 'ts')
                local tokens = tonumber(data[1])
                local lastTs = tonumber(data[2])
                if tokens == nil then
                    tokens = capacity
                    lastTs = nowMs
                end
                local elapsedSec = math.max(0, (nowMs - lastTs) / 1000)
                tokens = math.min(capacity, tokens + elapsedSec * refillPerSec)
                local allowed = 0
                local retryAfter = 0
                if tokens >= 1 then
                    tokens = tokens - 1
                    allowed = 1
                else
                    retryAfter = math.ceil((1 - tokens) / refillPerSec)
                end
                redis.call('HMSET', key, 'tokens', tokens, 'ts', nowMs)
                redis.call('EXPIRE', key, ttlSeconds)
            return {allowed, math.floor(tokens), retryAfter}
            """;

    private static final RedisScript<List<Long>> SCRIPT = RedisScript.of(TOKEN_BUCKET_LUA,
            (Class<List<Long>>) (Class<?>) List.class);

    @SuppressWarnings("unchecked")
    @Override
    public RateLimitResult check(String key, int maxReqAllowed, int windowSeconds) {
        try {
            String redisKey = "ratelimit:bucket:" + key;
            double refillPerSec = (double) maxReqAllowed / windowSeconds;

            long ttlSeconds = windowSeconds * 2;

            List<Long> result = redis.execute(SCRIPT,
                    List.of(redisKey),
                    String.valueOf(maxReqAllowed),
                    String.valueOf(refillPerSec),

                    String.valueOf(ttlSeconds));

            boolean allowed = result.get(0) == 1L;
            int remaining = result.get(1).intValue();
            int retryAfter = result.get(2).intValue();

            return allowed
                    ? RateLimitResult.allowed(remaining)
                    : RateLimitResult.declined(Math.max(1, retryAfter));

        } catch (DataAccessException e) {

            log.warn("Rate limiter Redis error, key={}, failOpen={}", key, failOpen,e);
            return failOpen
                    ? RateLimitResult.allowed(maxReqAllowed)
                    : RateLimitResult.declined(1);
        }
    }

}
