package com.seven11.vault.service;

import com.seven11.common.entity.Money;
import com.seven11.payment.processor.dto.PaymentProcessorResponse;
import com.seven11.vault.dto.request.TokenizeRequest;
import com.seven11.vault.dto.response.TokenizeResponse;
import jakarta.validation.Valid;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.UUID;

public interface VaultService
{

     TokenizeResponse tokenize(@Valid TokenizeRequest tokenizeRequest, UUID merchantId);

    PaymentProcessorResponse charge(UUID paymentId,String token, Money amount, Map<String, Object> methodDetails);
}
