package com.seven11.common.ratelimit;

public interface RateLimiter
{

    RateLimitResult check(String key,int maxReqAllowed, int windowSeconds);

}
