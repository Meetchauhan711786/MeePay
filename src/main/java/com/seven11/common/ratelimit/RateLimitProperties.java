package com.seven11.common.ratelimit;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "ratelimit")
public record RateLimitProperties(Rule defaultRule, Rule paymentsCreate) {
    public record Rule(int maxRequests, long windowSeconds) {}
}
