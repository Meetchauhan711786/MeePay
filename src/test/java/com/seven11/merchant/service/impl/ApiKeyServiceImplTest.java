package com.seven11.merchant.service.impl;

import com.seven11.common.enums.Environment;
import com.seven11.common.exceptions.BusinessRuleViolationException;
import com.seven11.merchant.cache.ApiKeyCache;
import com.seven11.merchant.dto.request.CreateApiKeyRequest;
import com.seven11.merchant.dto.response.ApiKeyCreateResponse;
import com.seven11.merchant.entities.ApiKey;
import com.seven11.merchant.entities.Merchant;
import com.seven11.merchant.mapper.ApiKeyMapper;
import com.seven11.merchant.repository.ApiKeyRepository;
import com.seven11.merchant.repository.MerchantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ApiKeyServiceImplTest {

    @Mock private ApiKeyRepository apiKeyRepository;
    @Mock private MerchantRepository merchantRepository;
    @Mock private ApiKeyMapper apiKeyMapper;
    @Mock private ApiKeyCache apiKeyCache;

    private PasswordEncoder passwordEncoder;
    private ApiKeyServiceImpl apiKeyService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        apiKeyService = new ApiKeyServiceImpl(
                apiKeyRepository, merchantRepository, apiKeyMapper, passwordEncoder, apiKeyCache
        );
    }

    @Test
    void createGeneratesPrefixedKeyAndStoresHashedSecret() {
        UUID merchantId = UUID.randomUUID();
        Merchant merchant = Merchant.builder().id(merchantId).name("Test").build();
        when(merchantRepository.findById(merchantId)).thenReturn(Optional.of(merchant));
        when(apiKeyRepository.save(any())).thenAnswer(inv -> {
            ApiKey key = inv.getArgument(0);
            key.setId(UUID.randomUUID());
            return key;
        });

        ApiKeyCreateResponse created = apiKeyService.create(merchantId, new CreateApiKeyRequest(Environment.TEST));

        assertTrue(created.keyId().startsWith("rzp_test_"));
        assertNotNull(created.keySecret());
        verify(apiKeyRepository).save(argThat(saved ->
                !saved.getKeySecretHash().equals(created.keySecret())
                        && passwordEncoder.matches(created.keySecret(), saved.getKeySecretHash())
        ));
    }

    @Test
    void rotatePreservesPreviousHashFor24hGracePeriodAndEvictsCache() {
        UUID merchantId = UUID.randomUUID();
        UUID keyEntityId = UUID.randomUUID();
        Merchant merchant = Merchant.builder().id(merchantId).build();
        String oldHash = passwordEncoder.encode("old-secret");

        ApiKey apiKey = ApiKey.builder()
                .id(keyEntityId)
                .merchant(merchant)
                .keyId("rzp_live_abc")
                .keySecretHash(oldHash)
                .environment(Environment.LIVE)
                .enabled(true)
                .build();

        when(apiKeyRepository.findById(keyEntityId)).thenReturn(Optional.of(apiKey));

        ApiKeyCreateResponse rotated = apiKeyService.rotate(merchantId, keyEntityId);

        assertEquals(oldHash, apiKey.getPreviousKeySecretHash());
        assertTrue(passwordEncoder.matches(rotated.keySecret(), apiKey.getKeySecretHash()));
        assertTrue(apiKey.isInGracePeriod());
        verify(apiKeyCache).evict("rzp_live_abc");
    }

    @Test
    void rotateDisabledKeyThrowsBusinessRuleViolation() {
        UUID merchantId = UUID.randomUUID();
        UUID keyEntityId = UUID.randomUUID();
        Merchant merchant = Merchant.builder().id(merchantId).build();

        ApiKey disabledKey = ApiKey.builder()
                .id(keyEntityId)
                .merchant(merchant)
                .keyId("rzp_live_revoked")
                .keySecretHash("hash")
                .environment(Environment.LIVE)
                .enabled(false)
                .build();

        when(apiKeyRepository.findById(keyEntityId)).thenReturn(Optional.of(disabledKey));

        assertThrows(
                BusinessRuleViolationException.class,
                () -> apiKeyService.rotate(merchantId, keyEntityId)
        );
        verify(apiKeyCache, never()).evict(any());
    }
}
