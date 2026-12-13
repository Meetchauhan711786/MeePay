package com.seven11.merchant.cache;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.Optional;

@Component
@Slf4j
@RequiredArgsConstructor
public class RedisApiKeyCache implements ApiKeyCache {

    private static final String PREFIX = "apikey:";
    private static final Duration DEFAULT_TTL = Duration.ofMinutes(5);

    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public Optional<ApiKeyCacheEntry> get(String keyId) {
        try {
            String json = stringRedisTemplate.opsForValue().get(PREFIX + keyId);
            if (json == null) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(json, ApiKeyCacheEntry.class));
        } catch (Exception e) {
            log.warn("ApiKey cache read failed, keyId: {}", keyId, e);
            return Optional.empty();
        }
    }

    @Override
    public void put(String keyId, ApiKeyCacheEntry apiKeyCacheEntry) {
        put(keyId, apiKeyCacheEntry, DEFAULT_TTL);
    }

    @Override
    public void put(String keyId, ApiKeyCacheEntry apiKeyCacheEntry, Duration ttl) {
        try {
            Duration effectiveTtl = ttl != null ? ttl : DEFAULT_TTL;
            stringRedisTemplate.opsForValue().set(
                    PREFIX + keyId,
                    objectMapper.writeValueAsString(apiKeyCacheEntry),
                    effectiveTtl
            );
            log.debug("ApiKey cache put success, keyId: {}", keyId);
        } catch (Exception e) {
            log.error("ApiKey cache put failed, keyId: {}", keyId, e);
        }
    }

    @Override
    public void evict(String keyId) {
        try {
            stringRedisTemplate.delete(PREFIX + keyId);
        } catch (Exception e) {
            log.warn("ApiKey cache evict failed, keyId: {}", keyId, e);
        }
    }
}
