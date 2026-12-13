package com.seven11.vault.service.impl;

import com.seven11.common.entity.Money;
import com.seven11.common.enums.CardBrand;
import com.seven11.common.exceptions.ResourceNotFoundException;
import com.seven11.payment.processor.PaymentProcessorRouter;
import com.seven11.payment.processor.dto.PaymentProcessorResponse;
import com.seven11.vault.dto.request.TokenizeRequest;
import com.seven11.vault.dto.response.TokenizeResponse;
import com.seven11.vault.entity.CardToken;
import com.seven11.vault.entity.VaultCard;
import com.seven11.vault.repository.CardTokenRepository;
import com.seven11.vault.repository.VaultCardRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.encrypt.AesBytesEncryptor;
import org.springframework.security.crypto.encrypt.BytesEncryptor;
import org.springframework.security.crypto.keygen.KeyGenerators;

import javax.crypto.spec.SecretKeySpec;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VaultServiceImplTest {

    @Mock private VaultCardRepository vaultCardRepository;
    @Mock private CardTokenRepository cardTokenRepository;
    @Mock private PaymentProcessorRouter paymentProcessorRouter;

    private VaultServiceImpl vaultService;

    @BeforeEach
    void setUp() {
        byte[] masterKey = KeyGenerators.secureRandom(32).generateKey();
        BytesEncryptor dekEncrypter = new AesBytesEncryptor(
                new SecretKeySpec(masterKey, "AES"),
                KeyGenerators.secureRandom(12),
                AesBytesEncryptor.CipherAlgorithm.GCM
        );
        vaultService = new VaultServiceImpl(
                vaultCardRepository,
                cardTokenRepository,
                dekEncrypter,
                paymentProcessorRouter
        );
    }

    @Test
    void tokenizeAndChargeRoundTripWithAesGcmEnvelopeEncryption() {
        when(vaultCardRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(cardTokenRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        UUID customerId = UUID.randomUUID();
        UUID merchantId = UUID.randomUUID();
        TokenizeRequest request = new TokenizeRequest(
                "4111111111111111", "123", 12, 2028, customerId, "Test Customer"
        );

        TokenizeResponse tokenized = vaultService.tokenize(request, merchantId);

        assertTrue(tokenized.token().startsWith("tok_"));
        assertEquals("1111", tokenized.lastFour());
        assertEquals(CardBrand.VISA, tokenized.cardBrand());

        ArgumentCaptor<VaultCard> cardCaptor = ArgumentCaptor.forClass(VaultCard.class);
        verify(vaultCardRepository).save(cardCaptor.capture());
        VaultCard savedCard = cardCaptor.getValue();
        assertNotNull(savedCard.getEncryptedPan());
        assertNotNull(savedCard.getEncryptedDek());

        CardToken storedToken = CardToken.builder()
                .token(tokenized.token())
                .vaultCard(savedCard)
                .merchant(merchantId)
                .customer(customerId)
                .build();

        when(cardTokenRepository.findByTokenAndRevokedAtIsNull(tokenized.token()))
                .thenReturn(Optional.of(storedToken));
        when(paymentProcessorRouter.charge(any()))
                .thenReturn(new PaymentProcessorResponse.Pending("CARD_PROCESSOR_123"));

        UUID paymentId = UUID.randomUUID();
        PaymentProcessorResponse response = vaultService.charge(
                paymentId, tokenized.token(), Money.inr(5000), Map.of("token", tokenized.token())
        );

        assertInstanceOf(PaymentProcessorResponse.Pending.class, response);
        verify(paymentProcessorRouter).charge(argThat(req ->
                "4111111111111111".equals(req.pan()) && "12/2028".equals(req.expiry())
        ));
    }

    @Test
    void chargeWithUnknownTokenThrowsResourceNotFound() {
        when(cardTokenRepository.findByTokenAndRevokedAtIsNull("tok_missing"))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> vaultService.charge(UUID.randomUUID(), "tok_missing", Money.inr(1000), Map.of())
        );
    }
}
