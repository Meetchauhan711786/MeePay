package com.seven11.payment.gateway.adapters;

import com.seven11.common.enums.PaymentMethod;
import com.seven11.payment.gateway.PaymentAdapter;
import com.seven11.payment.gateway.dto.PaymentRequest;
import com.seven11.payment.gateway.dto.PaymentResult;
import com.seven11.payment.processor.PaymentProcessorRouter;
import com.seven11.payment.processor.dto.PaymentProcessorRequest;
import com.seven11.payment.processor.dto.PaymentProcessorResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class NetBankingAdapter implements PaymentAdapter
{
    private final PaymentProcessorRouter paymentProcessorRouter;

    @Override
    public PaymentResult initiate(PaymentRequest paymentRequest)
    {
        log.info("Initiate Payment with NetBankingAdapter ,paymentId: {}",paymentRequest.paymentId());

        try {
        PaymentProcessorRequest paymentProcessorRequest= PaymentProcessorRequest.nonCard(
                paymentRequest.paymentId(),
                PaymentMethod.NET_BANKING,
                paymentRequest.amount(),
                paymentRequest.methodDetails()
        );

        PaymentProcessorResponse paymentProcessorResponse=
                paymentProcessorRouter.charge(paymentProcessorRequest);

        return switch (paymentProcessorResponse){
            case PaymentProcessorResponse.Failure failure->
                new PaymentResult.Failure(failure.errorCode(), failure.errorDescription());
            case PaymentProcessorResponse.Pending pending->
                    new PaymentResult.Pending(pending.processorReference());

            case PaymentProcessorResponse.Success success -> new PaymentResult.Success(success.bankReference());
        };
        } catch(Exception e) {
            log.warn("NetBanking failed, paymentId: {}", paymentRequest.paymentId(),e);
            return new PaymentResult.Failure("NBK_FAILED", e.getMessage());
        }
    }

    @Override
    public PaymentResult capture(UUID paymentId) {
        return new PaymentResult.Success("NBK_REF");
    }
}
