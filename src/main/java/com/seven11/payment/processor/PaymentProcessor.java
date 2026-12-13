package com.seven11.payment.processor;

import com.seven11.payment.processor.dto.PaymentProcessorRequest;
import com.seven11.payment.processor.dto.PaymentProcessorResponse;

public interface PaymentProcessor
{

    PaymentProcessorResponse charge(PaymentProcessorRequest request);
}
