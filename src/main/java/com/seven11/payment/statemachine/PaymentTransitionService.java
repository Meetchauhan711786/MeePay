package com.seven11.payment.statemachine;

import com.seven11.common.enums.PaymentActor;
import com.seven11.common.enums.PaymentEvent;
import com.seven11.common.enums.PaymentStatus;
import com.seven11.payment.entity.Payment;
import com.seven11.payment.entity.PaymentTransitionLog;
import com.seven11.payment.repository.PaymentTransitionLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class PaymentTransitionService
{

    private final PaymentStateMachine paymentStateMachine;
    private final PaymentTransitionLogRepository paymentTransitionLogRepository;

    public PaymentStatus apply(Payment payment, PaymentEvent event){
        PaymentStatus previousState = payment.getStatus();
        PaymentStatus next=paymentStateMachine.transition(payment.getStatus(),event);
        payment.setStatus(next);

                PaymentTransitionLog log =PaymentTransitionLog.builder()
                .payment(payment)
                .fromStatus(previousState)

                .event(event)
                .toStatus(next)
                .actor(PaymentActor.SYSTEM)

                .occurredAt(LocalDateTime.now())
                .build();

        paymentTransitionLogRepository.save(log);

        return next;
    }

}
