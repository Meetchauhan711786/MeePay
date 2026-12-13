package com.seven11.common.ratelimit;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.rate-limit.method",havingValue = "fixed")

public class FIxedWindowRateLimiter implements RateLimiter
{

      private final StringRedisTemplate stringRedisTemplate;

    @Override
    public RateLimitResult check(String key, int maxReqAllowed, int windowSeconds) {
        String redisKey="rate-limit:fixed:"+key;

        Long count=stringRedisTemplate.opsForValue().increment(redisKey);

        if (count == null )return RateLimitResult.allowed(maxReqAllowed);

        if (count == 1){

            stringRedisTemplate.expire(redisKey,Duration.ofSeconds(windowSeconds));
        }

        if (count > maxReqAllowed){

            Long ttl=stringRedisTemplate.getExpire(redisKey,TimeUnit.SECONDS);

            int retryAfter=(ttl!=null && ttl > 0) ? ttl.intValue():(int) windowSeconds;

            return RateLimitResult.declined(retryAfter);
        }
        return RateLimitResult.allowed((int) (maxReqAllowed-count));
    }
}
