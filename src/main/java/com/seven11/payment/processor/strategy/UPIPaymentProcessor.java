package com.seven11.payment.processor.strategy;

import com.seven11.common.util.RandomizerUtil;
import com.seven11.payment.processor.PaymentProcessor;
import com.seven11.payment.processor.dto.PaymentProcessorRequest;
import com.seven11.payment.processor.dto.PaymentProcessorResponse;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class UPIPaymentProcessor implements PaymentProcessor {

    @Override
    public PaymentProcessorResponse charge(PaymentProcessorRequest request) {
        final String vpaCodeFail = "fail@okaxis";

        String vpaCode = request.methodDetails() != null
                ? Objects.toString(request.methodDetails().get("vpa"), null)
                : null;

        if (vpaCodeFail.equals(vpaCode)) {
            return new PaymentProcessorResponse.Failure(
                    "UPI_REJECTED",
                    "Bank rejected the transaction registration"
            );
        }

        String processorRef = "UPI_PROCESSOR_" + RandomizerUtil.randomBase64(16);
        return new PaymentProcessorResponse.Pending(processorRef);
    }
}
