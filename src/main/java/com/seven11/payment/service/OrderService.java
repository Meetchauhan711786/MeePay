package com.seven11.payment.service;

import com.seven11.payment.dto.request.CreateOrderRequest;
import com.seven11.payment.dto.response.OrderResponse;
import com.seven11.payment.dto.response.PaymentResponse;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface OrderService
{
    OrderResponse create(UUID merchantId, CreateOrderRequest request);
    OrderResponse getById(UUID merchantId,UUID orderId);
    OrderResponse cancel(UUID merchantId,UUID orderId);
    List<PaymentResponse> listPayment(UUID merchantId, UUID orderId);

}
