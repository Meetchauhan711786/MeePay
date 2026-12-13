package com.seven11.vault.service.impl;

import com.seven11.common.entity.Money;
import com.seven11.common.enums.CardBrand;
import com.seven11.common.exceptions.ResourceNotFoundException;
import com.seven11.common.util.RandomizerUtil;
import com.seven11.payment.processor.PaymentProcessorRouter;
import com.seven11.payment.processor.dto.PaymentProcessorRequest;
import com.seven11.payment.processor.dto.PaymentProcessorResponse;
import com.seven11.vault.config.VaultEncryptionConfig;
import com.seven11.vault.dto.request.TokenizeRequest;
import com.seven11.vault.dto.response.TokenizeResponse;
import com.seven11.vault.entity.CardToken;
import com.seven11.vault.entity.VaultCard;
import com.seven11.vault.repository.CardTokenRepository;
import com.seven11.vault.repository.VaultCardRepository;
import com.seven11.vault.service.VaultService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.encrypt.BytesEncryptor;
import org.springframework.security.crypto.keygen.KeyGenerators;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class VaultServiceImpl implements VaultService {

    private final VaultCardRepository vaultCardRepository;
    private final CardTokenRepository cardTokenRepository;
    private final BytesEncryptor dekEncrypter;
    private final PaymentProcessorRouter paymentProcessorRouter;

    @Override
    @Transactional
    public TokenizeResponse tokenize(TokenizeRequest tokenizeRequest, UUID merchantId) {
        String lastFour = tokenizeRequest.pan().substring(tokenizeRequest.pan().length() - 4);
        String bin = tokenizeRequest.pan().substring(0, 6);
        CardBrand cardBrand = detectCardBrand(tokenizeRequest.pan());

        byte[] dek = KeyGenerators.secureRandom(32).generateKey();
        byte[] panBytes = tokenizeRequest.pan().getBytes(StandardCharsets.UTF_8);
        try {
            byte[] encryptedPan = VaultEncryptionConfig.panEncryptor(dek).encrypt(panBytes);
            byte[] encryptedDek = dekEncrypter.encrypt(dek);

            VaultCard vaultCard = VaultCard.builder()
                    .brand(cardBrand)
                    .expiryYear(tokenizeRequest.expiryYear().toString())
                    .expiryMonth(tokenizeRequest.expiryMonth().toString())
                    .bin(bin)
                    .lastFour(lastFour)
                    .encryptedDek(encryptedDek)
                    .encryptedPan(encryptedPan)
                    .cardHolderName(tokenizeRequest.cardHolderName())
                    .build();

            vaultCardRepository.save(vaultCard);

            String token = "tok_" + RandomizerUtil.randomBase64(32);

            cardTokenRepository.save(CardToken.builder()
                    .vaultCard(vaultCard)
                    .token(token)
                    .customer(tokenizeRequest.customerId())
                    .merchant(merchantId)
                    .build());

            return new TokenizeResponse(
                    token, lastFour, cardBrand, tokenizeRequest.expiryMonth(), tokenizeRequest.expiryYear()
            );
        } finally {
            Arrays.fill(dek, (byte) 0);
            Arrays.fill(panBytes, (byte) 0);
        }
    }

    @Override
    public PaymentProcessorResponse charge(UUID paymentId, String token, Money amount, Map<String, Object> methodDetails) {
        CardToken cardToken = cardTokenRepository.findByTokenAndRevokedAtIsNull(token)
                .orElseThrow(() -> new ResourceNotFoundException("CardToken", token));

        VaultCard vaultCard = cardToken.getVaultCard();
        byte[] dek = null;
        byte[] panBytes = null;

        try {
            dek = dekEncrypter.decrypt(vaultCard.getEncryptedDek());
            panBytes = VaultEncryptionConfig.panEncryptor(dek).decrypt(vaultCard.getEncryptedPan());

            String pan = new String(panBytes, StandardCharsets.UTF_8);
            String expiry = vaultCard.getExpiryMonth() + "/" + vaultCard.getExpiryYear();

            PaymentProcessorRequest paymentProcessorRequest = PaymentProcessorRequest
                    .card(paymentId, pan, expiry, amount, methodDetails);

            PaymentProcessorResponse response = paymentProcessorRouter.charge(paymentProcessorRequest);

            log.info("Vault charge registered, token={}****", token.substring(0, Math.min(4, token.length())));
            return response;
        } catch (Exception e) {
            log.warn("Vault charge failed, token={}****", token.substring(0, Math.min(4, token.length())), e);
            return new PaymentProcessorResponse.Failure("VAULT_CHARGE_FAILED", e.getMessage());
        } finally {
            if (dek != null) {
                Arrays.fill(dek, (byte) 0);
            }
            if (panBytes != null) {
                Arrays.fill(panBytes, (byte) 0);
            }
        }
    }

    private CardBrand detectCardBrand(String pan) {
        if (pan.startsWith("4")) return CardBrand.VISA;
        if (pan.startsWith("5") || pan.startsWith("2")) return CardBrand.MASTERCARD;
        if (pan.startsWith("37") || pan.startsWith("34")) return CardBrand.AMEX;
        return CardBrand.RUPAY;
    }
}
