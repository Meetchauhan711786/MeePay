package com.seven11.payment.gateway.adapters;

import com.seven11.payment.gateway.PaymentAdapter;
import com.seven11.payment.gateway.dto.PaymentRequest;
import com.seven11.payment.gateway.dto.PaymentResult;
import com.seven11.payment.processor.dto.PaymentProcessorResponse;
import com.seven11.vault.service.VaultService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class CardPaymentAdapter implements PaymentAdapter {

    private final VaultService vaultService;

    @Override
    public PaymentResult initiate(PaymentRequest paymentRequest) {
        String token = paymentRequest.methodDetails() != null
                ? Objects.toString(paymentRequest.methodDetails().get("token"), null)
                : null;
        if (token == null || token.isBlank()) {
            return new PaymentResult.Failure("MISSING_CARD_TOKEN", "Card token is required in methodDetails");
        }

        PaymentProcessorResponse response = vaultService.charge(
                paymentRequest.paymentId(),
                token,
                paymentRequest.amount(),
                paymentRequest.methodDetails()
        );

        return switch (response) {
            case PaymentProcessorResponse.Success success -> new PaymentResult.Success(success.bankReference());
            case PaymentProcessorResponse.Failure failure ->
                    new PaymentResult.Failure(failure.errorCode(), failure.errorDescription());
            case PaymentProcessorResponse.Pending pending -> new PaymentResult.Pending(pending.processorReference());
        };
    }

    @Override
    public PaymentResult capture(UUID paymentId) {
        return new PaymentResult.Success("CARD_REF");
    }
}
