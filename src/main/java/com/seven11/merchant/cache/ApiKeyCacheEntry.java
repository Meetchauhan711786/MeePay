package com.seven11.merchant.cache;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.seven11.common.enums.Environment;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.UUID;

@Builder

public record ApiKeyCacheEntry(
        String keyId,
        String keySecretHash,
        String previousKeySecretHash,
        LocalDateTime gracePeriodExpiresAt,
        UUID merchantId,
        Environment environment,
        boolean enabled,
        boolean notFound

)
{
    @JsonIgnore
    public boolean isInGracePeriod(){
        return gracePeriodExpiresAt!=null && LocalDateTime.now().isBefore(gracePeriodExpiresAt);

    }

}
