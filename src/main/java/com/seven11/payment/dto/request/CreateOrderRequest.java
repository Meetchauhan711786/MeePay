package com.seven11.payment.dto.request;

import com.seven11.common.entity.Money;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.Map;

public record CreateOrderRequest(

        @NotNull(message = "Amount is required")
        Money amount,

        @Size(max = 100)

        String receipt,

        Map<String, Object> notes,

        LocalDateTime expiresAt

) {
}
