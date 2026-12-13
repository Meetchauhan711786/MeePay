package com.seven11.payment.service;

import com.seven11.payment.dto.request.PaymentInitRequest;
import com.seven11.payment.dto.response.PaymentResponse;

import java.util.UUID;

public interface PaymentService {

    default PaymentResponse initiate(UUID merchantId, PaymentInitRequest request) {
        return initiate(merchantId, request, null);
    }

    PaymentResponse initiate(UUID merchantId, PaymentInitRequest request, String idempotencyKey);

    PaymentResponse capture(UUID merchantId, UUID paymentId);

    void resolveAuthorization(UUID paymentId, boolean approve, String bankRef, String errorCode, String errorDescription);
}
