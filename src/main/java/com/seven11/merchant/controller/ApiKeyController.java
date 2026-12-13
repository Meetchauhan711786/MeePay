package com.seven11.merchant.controller;

import com.seven11.merchant.dto.request.CreateApiKeyRequest;
import com.seven11.merchant.dto.response.ApiKeyCreateResponse;
import com.seven11.merchant.dto.response.ApiKeyResponse;
import com.seven11.merchant.security.MerchantContext;
import com.seven11.merchant.service.ApiKeyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1/merchants/api-keys")
@RequiredArgsConstructor
public class ApiKeyController
{

    private final ApiKeyService apiKeyService;
    private final MerchantContext merchantContext;

    @PostMapping
    public ResponseEntity<ApiKeyCreateResponse>create(@Valid @RequestBody CreateApiKeyRequest request)
    {

        return ResponseEntity.status(HttpStatus.CREATED).body(apiKeyService.create(merchantContext.getMerchantId(),request));

    }

    @GetMapping
    public ResponseEntity<List<ApiKeyResponse>>list(){
        return ResponseEntity.ok(apiKeyService.listByMerchant(merchantContext.getMerchantId()));
    }

    @DeleteMapping("/{keyId}")
    public ResponseEntity<Void>revoke(@PathVariable UUID keyId)
    {
        apiKeyService.revoke(merchantContext.getMerchantId(),keyId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{keyId}/rotate")
    public ResponseEntity<ApiKeyCreateResponse>rotateKey(@PathVariable UUID keyId){
        return ResponseEntity.ok(apiKeyService.rotate(merchantContext.getMerchantId(),keyId));
    }
}
