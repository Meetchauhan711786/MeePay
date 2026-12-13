package com.seven11.merchant.cache;

import java.time.Duration;
import java.util.Optional;

public interface ApiKeyCache
{

    Optional<ApiKeyCacheEntry>get(String keyId);

    void put(String keyId, ApiKeyCacheEntry apiKeyCacheEntry, Duration ttl);

    void evict(String keyId);

    void put(String keyId, ApiKeyCacheEntry apiKeyCacheEntry);
}
