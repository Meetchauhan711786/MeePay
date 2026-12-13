package com.seven11.payment.service.impl;

import com.seven11.common.enums.OrderStatus;
import com.seven11.common.enums.PaymentEvent;
import com.seven11.common.enums.PaymentStatus;
import com.seven11.common.exceptions.BusinessRuleViolationException;
import com.seven11.common.exceptions.ResourceNotFoundException;
import com.seven11.payment.dto.request.PaymentInitRequest;
import com.seven11.payment.dto.response.PaymentResponse;
import com.seven11.payment.entity.OrderRecord;
import com.seven11.payment.entity.Payment;
import com.seven11.payment.gateway.PaymentGatewayRouter;
import com.seven11.payment.gateway.dto.PaymentRequest;
import com.seven11.payment.gateway.dto.PaymentResult;
import com.seven11.payment.mapper.PaymentMapper;
import com.seven11.payment.repository.OrderRepository;
import com.seven11.payment.repository.PaymentRepository;
import com.seven11.payment.service.PaymentService;
import com.seven11.payment.statemachine.PaymentTransitionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentServiceImpl implements PaymentService {

    private static final Set<PaymentStatus> ACTIVE_OR_COMPLETED_STATUSES = EnumSet.of(
            PaymentStatus.AUTHORIZING,
            PaymentStatus.AUTHORIZED,
            PaymentStatus.CAPTURING,
            PaymentStatus.CAPTURED,
            PaymentStatus.SETTLED
    );

    private final PaymentRepository paymentRepository;
    private final OrderRepository orderRepository;
    private final PaymentGatewayRouter paymentGatewayRouter;
    private final PaymentMapper paymentMapper;
    private final PaymentTransitionService paymentTransitionService;

    @Override
    @Transactional
    public PaymentResponse initiate(UUID merchantId, PaymentInitRequest request, String idempotencyKey) {
        OrderRecord order = orderRepository.findByIdAndMerchantIdForUpdate(request.orderId(), merchantId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", request.orderId()));

        if (order.getOrderStatus() != OrderStatus.CREATED && order.getOrderStatus() != OrderStatus.ATTEMPTED) {
            throw new BusinessRuleViolationException(
                    "ORDER_NOT_PAYABLE",
                    "Order cannot accept payment in status: " + order.getOrderStatus()
            );
        }

        if (order.getExpiresAt() != null && LocalDateTime.now().isAfter(order.getExpiresAt())) {
            throw new BusinessRuleViolationException("ORDER_EXPIRED", "Order has expired");
        }

        if (paymentRepository.existsByOrder_IdAndStatusIn(order.getId(), ACTIVE_OR_COMPLETED_STATUSES)) {
            throw new BusinessRuleViolationException(
                    "PAYMENT_ALREADY_ACTIVE",
                    "An active or completed payment already exists for order: " + order.getId()
            );
        }

        order.setOrderStatus(OrderStatus.ATTEMPTED);
        order.setAttempts(order.getAttempts() + 1);

        String resolvedIdempotencyKey = (idempotencyKey != null && !idempotencyKey.isBlank())
                ? idempotencyKey.trim()
                : UUID.randomUUID().toString();

        Payment payment = Payment.builder()
                .order(order)
                .merchantId(merchantId)
                .amount(order.getAmount())
                .status(PaymentStatus.CREATED)
                .method(request.method())
                .idempotencyKey(resolvedIdempotencyKey)
                .methodDetails(request.methodDetails())
                .build();
        payment = paymentRepository.save(payment);

        PaymentRequest paymentReq = new PaymentRequest(
                payment.getId(),
                request.orderId(),
                merchantId,
                order.getAmount(),
                request.method(),
                request.methodDetails()
        );

        paymentTransitionService.apply(payment, PaymentEvent.AUTHORIZE_ATTEMPT);
        PaymentResult paymentResult = paymentGatewayRouter.initiate(paymentReq);

        switch (paymentResult) {
            case PaymentResult.Pending pending -> payment.setProcessorReference(pending.registrationRef());
            case PaymentResult.Failure failure -> {
                paymentTransitionService.apply(payment, PaymentEvent.AUTHORIZE_FAIL);
                payment.setErrorCode(failure.errorCode());
                payment.setErrorDescription(failure.errorDescription());
                payment.setFailedAt(LocalDateTime.now());
            }
            case PaymentResult.Success success -> {
                paymentTransitionService.apply(payment, PaymentEvent.AUTHORIZE_SUCCESS);
                payment.setBankReference(success.bankReference());
                payment.setAuthorizedAt(LocalDateTime.now());
                paymentTransitionService.apply(payment, PaymentEvent.CAPTURE_REQUEST);
                paymentTransitionService.apply(payment, PaymentEvent.CAPTURE_SUCCESS);
                payment.setCapturedAt(LocalDateTime.now());
                order.setOrderStatus(OrderStatus.PAID);
            }
        }

        payment = paymentRepository.save(payment);
        orderRepository.save(order);
        return paymentMapper.toResponse(payment);
    }

    @Override
    @Transactional
    public PaymentResponse capture(UUID merchantId, UUID paymentId) {
        Payment payment = paymentRepository.findByIdAndMerchantId(paymentId, merchantId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment", paymentId));

        paymentTransitionService.apply(payment, PaymentEvent.CAPTURE_REQUEST);
        PaymentResult paymentResult = paymentGatewayRouter.capture(payment.getMethod(), paymentId);

        switch (paymentResult) {
            case PaymentResult.Success success -> {
                paymentTransitionService.apply(payment, PaymentEvent.CAPTURE_SUCCESS);
                payment.setCapturedAt(LocalDateTime.now());
                payment.getOrder().setOrderStatus(OrderStatus.PAID);
                log.info("Payment captured, paymentId={}", paymentId);
            }
            case PaymentResult.Pending pending -> payment.setProcessorReference(pending.registrationRef());
            case PaymentResult.Failure failure -> {
                paymentTransitionService.apply(payment, PaymentEvent.CAPTURE_FAIL);
                payment.setErrorCode(failure.errorCode());
                payment.setErrorDescription(failure.errorDescription());
                payment.setFailedAt(LocalDateTime.now());
                log.warn("Payment capture failed, paymentId={}", paymentId);
            }
        }

        payment = paymentRepository.save(payment);
        return paymentMapper.toResponse(payment);
    }

    @Override
    @Transactional
    public void resolveAuthorization(UUID paymentId, boolean approve, String bankRef, String errorCode, String errorDescription) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment", paymentId));

        if (payment.getStatus() != PaymentStatus.AUTHORIZING) {
            log.warn("Payment is not in AUTHORIZING state, paymentId={}, status={}", paymentId, payment.getStatus());
            return;
        }

        OrderRecord orderRecord = payment.getOrder();

        if (approve) {
            paymentTransitionService.apply(payment, PaymentEvent.AUTHORIZE_SUCCESS);
            payment.setBankReference(bankRef);
            payment.setAuthorizedAt(LocalDateTime.now());

            paymentTransitionService.apply(payment, PaymentEvent.CAPTURE_REQUEST);
            PaymentResult captureResult = paymentGatewayRouter.capture(payment.getMethod(), paymentId);

            if (captureResult instanceof PaymentResult.Success) {
                paymentTransitionService.apply(payment, PaymentEvent.CAPTURE_SUCCESS);
                payment.setCapturedAt(LocalDateTime.now());
                orderRecord.setOrderStatus(OrderStatus.PAID);
            } else if (captureResult instanceof PaymentResult.Failure failure) {
                paymentTransitionService.apply(payment, PaymentEvent.CAPTURE_FAIL);
                payment.setErrorCode(failure.errorCode());
                payment.setErrorDescription(failure.errorDescription());
                payment.setFailedAt(LocalDateTime.now());
            }
        } else {
            paymentTransitionService.apply(payment, PaymentEvent.AUTHORIZE_FAIL);
            payment.setErrorCode(errorCode);
            payment.setErrorDescription(errorDescription);
            payment.setFailedAt(LocalDateTime.now());
        }

        paymentRepository.save(payment);
        orderRepository.save(orderRecord);
    }
}
