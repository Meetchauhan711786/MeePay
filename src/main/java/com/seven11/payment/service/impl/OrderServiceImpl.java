package com.seven11.payment.service.impl;

import com.seven11.common.enums.OrderStatus;
import com.seven11.common.exceptions.BusinessRuleViolationException;
import com.seven11.common.exceptions.DuplicateResourceException;
import com.seven11.common.exceptions.ResourceNotFoundException;
import com.seven11.payment.dto.request.CreateOrderRequest;
import com.seven11.payment.dto.response.OrderResponse;
import com.seven11.payment.dto.response.PaymentResponse;
import com.seven11.payment.entity.OrderRecord;
import com.seven11.payment.entity.Payment;
import com.seven11.payment.mapper.OrderMapper;
import com.seven11.payment.mapper.PaymentMapper;
import com.seven11.payment.repository.OrderRepository;
import com.seven11.payment.repository.PaymentRepository;
import com.seven11.payment.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.seven11.common.enums.OrderStatus.CANCELLED;

@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService
{

    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentMapper paymentMapper;
    private final OrderMapper orderMapper;

    @Value("${payment.order.default-order-expiry-minutes:30}")
    private int defaultOrderExpiryMinutes;
    @Override
    @Transactional
    public OrderResponse create(UUID merchantId, CreateOrderRequest request) {

        if (request.receipt() != null && orderRepository.existsByMerchantIdAndReceipt(merchantId, request.receipt())) {
            throw new DuplicateResourceException("ORDER_RECEIPT_DUPLICATE", "Order with receipt already exists: " + request.receipt());
        }

        OrderRecord order = OrderRecord.builder()
                .merchantId(merchantId)
                .receipt(request.receipt())
                .amount(request.amount())
                .notes(request.notes())

                .orderStatus(OrderStatus.CREATED)
                .expiresAt(request.expiresAt() != null ? request.expiresAt() :
                        LocalDateTime.now().plusMinutes(defaultOrderExpiryMinutes))
                .build();

        order = orderRepository.save(order);

        return orderMapper.toResponse(order);
    }

    @Override
    public OrderResponse getById(UUID merchantId, UUID orderId) {
        OrderRecord order = orderRepository.findByIdAndMerchantId(orderId, merchantId)

                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));

        return orderMapper.toResponse(order);
    }

    @Override
    @Transactional
    public OrderResponse cancel(UUID merchantId, UUID orderId) {
        OrderRecord order = orderRepository.findByIdAndMerchantId(orderId, merchantId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));
        if (order.getOrderStatus()== CANCELLED || order.getOrderStatus()==OrderStatus.PAID)
            throw new BusinessRuleViolationException("ORDER_CANNOT_CANCEL","Cannot cancle order with orderStatus:"+order.getOrderStatus().name());

       order.setOrderStatus(CANCELLED);

        return orderMapper.toResponse(order);
    }

    @Override
    public List<PaymentResponse> listPayment(UUID merchantId, UUID orderId) {
        OrderRecord order = orderRepository.findByIdAndMerchantId(orderId, merchantId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));

        List<Payment> paymentList=paymentRepository.findByOrder_Id(orderId);

        return paymentMapper.toResponseList(paymentList);
    }

}
