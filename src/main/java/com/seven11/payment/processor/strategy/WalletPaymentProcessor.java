package com.seven11.payment.processor.strategy;

import com.seven11.common.util.RandomizerUtil;
import com.seven11.payment.processor.PaymentProcessor;
import com.seven11.payment.processor.dto.PaymentProcessorRequest;
import com.seven11.payment.processor.dto.PaymentProcessorResponse;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class WalletPaymentProcessor implements PaymentProcessor {

    private static final String WALLET_FAIL = "WALLET_FAIL";

    @Override
    public PaymentProcessorResponse charge(PaymentProcessorRequest request) {
        String walletProvider = request.methodDetails() != null
                ? Objects.toString(request.methodDetails().get("wallet"), null)
                : null;

        if (WALLET_FAIL.equals(walletProvider)) {
            return new PaymentProcessorResponse.Failure(
                    "WALLET_REJECTED",
                    "Wallet provider rejected the transaction"
            );
        }

        String processorRef = "WALLET_PROCESSOR_" + RandomizerUtil.randomBase64(16);
        return new PaymentProcessorResponse.Pending(processorRef);
    }
}
