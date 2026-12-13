package com.seven11.merchant.dto.request;

import com.seven11.common.enums.Environment;
import jakarta.validation.constraints.NotNull;

public record CreateApiKeyRequest(
        @NotNull
        Environment environment
) {
}
