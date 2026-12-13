package com.seven11.merchant.cache;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RedisApiKeyCacheTest {

    @Mock private StringRedisTemplate stringRedisTemplate;
    @Mock private ValueOperations<String, String> valueOperations;

    @Test
    void putHonorsCustomNegativeCacheTtlAndRoundTripsEntry() {
        ObjectMapper objectMapper = new ObjectMapper();
        RedisApiKeyCache cache = new RedisApiKeyCache(stringRedisTemplate, objectMapper);
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);

        ApiKeyCacheEntry negativeEntry = ApiKeyCacheEntry.builder()
                .keyId("rzp_test_missing")
                .notFound(true)
                .build();

        cache.put("rzp_test_missing", negativeEntry, Duration.ofSeconds(60));

        verify(valueOperations).set(
                eq("apikey:rzp_test_missing"),
                anyString(),
                eq(Duration.ofSeconds(60))
        );

        String serialized = objectMapper.writeValueAsString(negativeEntry);
        when(valueOperations.get("apikey:rzp_test_missing")).thenReturn(serialized);

        Optional<ApiKeyCacheEntry> loaded = cache.get("rzp_test_missing");
        assertTrue(loaded.isPresent());
        assertTrue(loaded.get().notFound());
    }
}
