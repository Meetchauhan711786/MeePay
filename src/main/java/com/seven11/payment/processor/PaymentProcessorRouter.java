package com.seven11.payment.processor;

import com.seven11.common.enums.PaymentMethod;
import com.seven11.payment.processor.dto.PaymentProcessorRequest;
import com.seven11.payment.processor.dto.PaymentProcessorResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class PaymentProcessorRouter implements PaymentProcessor
{

    private final Map<PaymentMethod,PaymentProcessor> paymentProcessors;

    @Override
    public PaymentProcessorResponse charge(PaymentProcessorRequest request)
    {
        PaymentProcessor paymentProcessor= paymentProcessors.get(request.paymentMethod());
        if (paymentProcessor==null)
            throw new IllegalArgumentException("No payment adapter registered for method: "+request.paymentMethod());

        return paymentProcessor.charge(request);
    }
}
