package com.seven11.payment.config;

import com.seven11.common.enums.PaymentMethod;
import com.seven11.payment.processor.PaymentProcessor;
import com.seven11.payment.processor.strategy.CardPaymentProcessor;
import com.seven11.payment.processor.strategy.NetBankingPaymentProcessor;
import com.seven11.payment.processor.strategy.UPIPaymentProcessor;
import com.seven11.payment.processor.strategy.WalletPaymentProcessor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

@Configuration
@RequiredArgsConstructor
public class PaymentProcessorConfig {

    private final CardPaymentProcessor cardPaymentProcessor;
    private final NetBankingPaymentProcessor netBankingPaymentProcessor;
    private final UPIPaymentProcessor upiPaymentProcessor;
    private final WalletPaymentProcessor walletPaymentProcessor;

    @Bean
    Map<PaymentMethod, PaymentProcessor> paymentProcessorMap() {
        return Map.of(
                PaymentMethod.CARD, cardPaymentProcessor,
                PaymentMethod.NET_BANKING, netBankingPaymentProcessor,
                PaymentMethod.UPI, upiPaymentProcessor,
                PaymentMethod.WALLET, walletPaymentProcessor
        );
    }
}
