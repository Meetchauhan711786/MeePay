package com.seven11.payment.gateway.dto;

import com.seven11.common.entity.Money;
import com.seven11.common.enums.PaymentMethod;

import java.util.Map;
import java.util.UUID;

public record PaymentRequest(
        UUID paymentId,
        UUID orderId,
        UUID merchantId,
        Money amount,
        PaymentMethod method,
        Map<String, Object> methodDetails

)
{

}
