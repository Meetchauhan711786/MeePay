package com.seven11.payment.processor.dto;

import com.seven11.common.entity.Money;
import com.seven11.common.enums.PaymentMethod;

import java.util.Map;
import java.util.UUID;

public record PaymentProcessorRequest(
        UUID processingId,
        UUID paymentId,
        PaymentMethod paymentMethod,
        Money amount,
        String pan,
        String expiry,
        Map<String,Object> methodDetails

)
{
    public static PaymentProcessorRequest card(UUID paymentId,String pan,String expiry,Money amount,Map<String,Object>methodDetails){
        return new PaymentProcessorRequest(UUID.randomUUID(),paymentId,PaymentMethod.CARD,amount,pan,expiry,methodDetails);
    }

    public static PaymentProcessorRequest nonCard(UUID paymentId,PaymentMethod method,Money amount,Map<String,Object>methodDetails){
        return new PaymentProcessorRequest(UUID.randomUUID(),paymentId,method,amount,null,null,methodDetails);
    }

}
