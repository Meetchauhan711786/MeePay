package com.seven11.payment.service.impl;

import com.seven11.common.entity.Money;
import com.seven11.common.enums.OrderStatus;
import com.seven11.common.enums.PaymentMethod;
import com.seven11.common.enums.PaymentStatus;
import com.seven11.common.exceptions.BusinessRuleViolationException;
import com.seven11.payment.dto.request.PaymentInitRequest;
import com.seven11.payment.dto.response.PaymentResponse;
import com.seven11.payment.entity.OrderRecord;
import com.seven11.payment.entity.Payment;
import com.seven11.payment.gateway.PaymentGatewayRouter;
import com.seven11.payment.gateway.dto.PaymentResult;
import com.seven11.payment.mapper.PaymentMapper;
import com.seven11.payment.repository.OrderRepository;
import com.seven11.payment.repository.PaymentRepository;
import com.seven11.payment.repository.PaymentTransitionLogRepository;
import com.seven11.payment.statemachine.PaymentStateMachine;
import com.seven11.payment.statemachine.PaymentTransitionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceImplTest {

    @Mock private PaymentRepository paymentRepository;
    @Mock private OrderRepository orderRepository;
    @Mock private PaymentGatewayRouter paymentGatewayRouter;
    @Mock private PaymentMapper paymentMapper;
    @Mock private PaymentTransitionLogRepository transitionLogRepository;

    private PaymentServiceImpl paymentService;

    @BeforeEach
    void setUp() {
        PaymentTransitionService transitionService = new PaymentTransitionService(
                new PaymentStateMachine(), transitionLogRepository
        );
        paymentService = new PaymentServiceImpl(
                paymentRepository, orderRepository, paymentGatewayRouter, paymentMapper, transitionService
        );
    }

    @Test
    void initiateMovesPaymentToAuthorizingAndMarksOrderAttempted() {
        UUID merchantId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        OrderRecord order = OrderRecord.builder()
                .id(orderId)
                .merchantId(merchantId)
                .amount(Money.inr(2500))
                .orderStatus(OrderStatus.CREATED)
                .attempts(0)
                .expiresAt(LocalDateTime.now().plusMinutes(15))
                .build();

        when(orderRepository.findByIdAndMerchantIdForUpdate(orderId, merchantId)).thenReturn(Optional.of(order));
        when(paymentRepository.existsByOrder_IdAndStatusIn(eq(orderId), any())).thenReturn(false);
        when(paymentRepository.save(any())).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            if (p.getId() == null) p.setId(UUID.randomUUID());
            return p;
        });
        when(paymentGatewayRouter.initiate(any())).thenReturn(new PaymentResult.Pending("UPI_PROC_123"));
        when(paymentMapper.toResponse(any())).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            return new PaymentResponse(
                    p.getId(), orderId, merchantId, p.getAmount(), p.getStatus(),
                    p.getMethod(), p.getMethodDetails(), p.getErrorCode(),
                    p.getErrorDescription(), p.getCapturedAt(), p.getCreatedAt()
            );
        });

        PaymentInitRequest req = new PaymentInitRequest(orderId, PaymentMethod.UPI, Map.of("vpa", "user@okaxis"));
        PaymentResponse res = paymentService.initiate(merchantId, req, "idem-key-1");

        assertEquals(PaymentStatus.AUTHORIZING, res.status());
        assertEquals(OrderStatus.ATTEMPTED, order.getOrderStatus());
        assertEquals(1, order.getAttempts());
        verify(transitionLogRepository).save(any());
    }

    @Test
    void initiateRejectsConcurrentOrDuplicateActivePaymentForOrder() {
        UUID merchantId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        OrderRecord order = OrderRecord.builder()
                .id(orderId)
                .merchantId(merchantId)
                .amount(Money.inr(2500))
                .orderStatus(OrderStatus.ATTEMPTED)
                .expiresAt(LocalDateTime.now().plusMinutes(15))
                .build();

        when(orderRepository.findByIdAndMerchantIdForUpdate(orderId, merchantId)).thenReturn(Optional.of(order));
        when(paymentRepository.existsByOrder_IdAndStatusIn(eq(orderId), any())).thenReturn(true);

        PaymentInitRequest req = new PaymentInitRequest(orderId, PaymentMethod.WALLET, Map.of("wallet", "PAYTM"));

        assertThrows(
                BusinessRuleViolationException.class,
                () -> paymentService.initiate(merchantId, req, "idem-key-2")
        );
        verify(paymentGatewayRouter, never()).initiate(any());
    }

    @Test
    void resolveAuthorizationApprovedAutoCapturesAndMarksOrderPaid() {
        UUID orderId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        OrderRecord order = OrderRecord.builder()
                .id(orderId)
                .orderStatus(OrderStatus.ATTEMPTED)
                .build();
        Payment payment = Payment.builder()
                .id(paymentId)
                .order(order)
                .method(PaymentMethod.WALLET)
                .status(PaymentStatus.AUTHORIZING)
                .build();

        when(paymentRepository.findById(paymentId)).thenReturn(Optional.of(payment));
        when(paymentGatewayRouter.capture(PaymentMethod.WALLET, paymentId))
                .thenReturn(new PaymentResult.Success("WALLET_REF"));

        paymentService.resolveAuthorization(paymentId, true, "SIM_BANK_REF_1", null, null);

        assertEquals(PaymentStatus.CAPTURED, payment.getStatus());
        assertEquals(OrderStatus.PAID, order.getOrderStatus());
        assertNotNull(payment.getCapturedAt());
        verify(transitionLogRepository, times(3)).save(any());
    }
}
