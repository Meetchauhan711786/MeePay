package com.seven11.payment.statemachine;

import com.seven11.common.enums.PaymentEvent;
import com.seven11.common.enums.PaymentStatus;
import com.seven11.common.exceptions.InvalidStateTransitionException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PaymentStateMachineTest {

    private final PaymentStateMachine stateMachine = new PaymentStateMachine();

    @Test
    void validPaymentLifecycleTransitionsSucceed() {
        PaymentStatus authorizing = stateMachine.transition(PaymentStatus.CREATED, PaymentEvent.AUTHORIZE_ATTEMPT);
        assertEquals(PaymentStatus.AUTHORIZING, authorizing);

        PaymentStatus authorized = stateMachine.transition(authorizing, PaymentEvent.AUTHORIZE_SUCCESS);
        assertEquals(PaymentStatus.AUTHORIZED, authorized);

        PaymentStatus capturing = stateMachine.transition(authorized, PaymentEvent.CAPTURE_REQUEST);
        assertEquals(PaymentStatus.CAPTURING, capturing);

        PaymentStatus captured = stateMachine.transition(capturing, PaymentEvent.CAPTURE_SUCCESS);
        assertEquals(PaymentStatus.CAPTURED, captured);

        PaymentStatus settled = stateMachine.transition(captured, PaymentEvent.SETTLE);
        assertEquals(PaymentStatus.SETTLED, settled);
    }

    @Test
    void illegalTransitionThrowsInvalidStateTransitionException() {
        assertThrows(
                InvalidStateTransitionException.class,
                () -> stateMachine.transition(PaymentStatus.CREATED, PaymentEvent.CAPTURE_SUCCESS)
        );
    }
}
