package com.seven11.payment.processor.strategy;

import com.seven11.common.util.RandomizerUtil;
import com.seven11.payment.processor.PaymentProcessor;
import com.seven11.payment.processor.dto.PaymentProcessorRequest;
import com.seven11.payment.processor.dto.PaymentProcessorResponse;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class NetBankingPaymentProcessor implements PaymentProcessor {

    @Override
    public PaymentProcessorResponse charge(PaymentProcessorRequest request) {
        final String bankCodeFail = "BANK_CODE_FAIL";

        String bankCode = request.methodDetails() != null
                ? Objects.toString(request.methodDetails().get("bank"), null)
                : null;

        if (bankCodeFail.equals(bankCode)) {
            return new PaymentProcessorResponse.Failure(
                    "BANK_REJECTED",
                    "Bank rejected the transaction registration"
            );
        }

        String processorRef = "NBK_PROCESSOR_" + RandomizerUtil.randomBase64(16);
        return new PaymentProcessorResponse.Pending(processorRef);
    }
}
