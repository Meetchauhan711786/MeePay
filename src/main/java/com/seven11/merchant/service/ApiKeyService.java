package com.seven11.merchant.service;

import com.seven11.merchant.dto.request.CreateApiKeyRequest;
import com.seven11.merchant.dto.response.ApiKeyCreateResponse;
import com.seven11.merchant.dto.response.ApiKeyResponse;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

public interface ApiKeyService
{
     ApiKeyCreateResponse create(UUID merchantId, CreateApiKeyRequest request);

     List<ApiKeyResponse> listByMerchant(UUID merchantId);

    void revoke(UUID merchantId, UUID keyId);

     ApiKeyCreateResponse rotate(UUID merchantId, UUID keyId);
}
