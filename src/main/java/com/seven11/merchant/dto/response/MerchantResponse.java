package com.seven11.merchant.dto.response;

import com.seven11.common.enums.BusinessType;
import com.seven11.common.enums.MerchantStatus;

import java.util.UUID;

public record MerchantResponse(
        UUID id,
        String name,
        String email,
        String businessName,
        BusinessType businessType,
        MerchantStatus merchantStatus
) {
}
