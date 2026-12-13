package com.seven11.vault.dto.response;

import com.seven11.common.enums.CardBrand;
import jakarta.validation.constraints.NotNull;

import javax.smartcardio.Card;

public record TokenizeResponse(
        String token,
        String lastFour,
        CardBrand cardBrand,
        Integer expiryMonth,
        Integer expiryYear
        )
{

}
