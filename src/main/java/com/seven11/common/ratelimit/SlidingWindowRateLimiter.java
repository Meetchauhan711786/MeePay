package com.seven11.common.ratelimit;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.rate-limit.method",havingValue = "sliding")
public class SlidingWindowRateLimiter implements RateLimiter
{
    private final StringRedisTemplate stringRedisTemplate;

    @Override
    public RateLimitResult check(String key, int maxReqAllowed, int windowSeconds) {

        long nowMs= System.currentTimeMillis();
        long floorMs=nowMs - windowSeconds* 1000L;

        String redisKey="rate-limit:sliding:"+key;
       var zSet = stringRedisTemplate.opsForZSet();

        zSet.removeRangeByScore(redisKey,Double.NEGATIVE_INFINITY,floorMs);

        Long count = zSet.zCard(redisKey);

        long current = count != null ? count : 0;

        if (current >= maxReqAllowed){
            var oldest=zSet.rangeWithScores(redisKey,0,0);

            int retryAfter=1;

            if (oldest != null && !oldest.isEmpty()){

                Double oldestScore=oldest.iterator().next().getScore();
                long windowExpiresAt=oldestScore.longValue()+windowSeconds*1000L;

                retryAfter= (int) Math.ceil((windowExpiresAt-nowMs)/1000.0);
            }
            return RateLimitResult.declined(retryAfter);
        }
        zSet.add(redisKey, UUID.randomUUID().toString(), nowMs);
        stringRedisTemplate.expire(redisKey, Duration.ofSeconds(windowSeconds+1));
        return RateLimitResult.allowed((int) (maxReqAllowed - current - 1));

    }
}
