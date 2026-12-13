package com.seven11.payment.config;

import com.seven11.common.enums.PaymentMethod;
import com.seven11.payment.gateway.PaymentAdapter;
import com.seven11.payment.gateway.adapters.CardPaymentAdapter;
import com.seven11.payment.gateway.adapters.NetBankingAdapter;
import com.seven11.payment.gateway.adapters.UPIPaymentAdapter;
import com.seven11.payment.gateway.adapters.WalletPaymentAdapter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

@Configuration
@RequiredArgsConstructor
public class PaymentAdapterConfig {

    private final NetBankingAdapter netBankingAdapter;
    private final CardPaymentAdapter cardPaymentAdapter;
    private final UPIPaymentAdapter upiPaymentAdapter;
    private final WalletPaymentAdapter walletPaymentAdapter;

    @Bean
    public Map<PaymentMethod, PaymentAdapter> paymentAdapterMap() {
        return Map.of(
                PaymentMethod.CARD, cardPaymentAdapter,
                PaymentMethod.NET_BANKING, netBankingAdapter,
                PaymentMethod.UPI, upiPaymentAdapter,
                PaymentMethod.WALLET, walletPaymentAdapter
        );
    }
}
