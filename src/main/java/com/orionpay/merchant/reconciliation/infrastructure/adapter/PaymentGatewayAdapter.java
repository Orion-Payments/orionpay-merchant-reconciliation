package com.orionpay.merchant.reconciliation.infrastructure.adapter;

import com.orionpay.merchant.reconciliation.domain.entity.PayoutResolution;
import com.orionpay.merchant.reconciliation.domain.port.PaymentServicePort;
import com.orionpay.merchant.reconciliation.domain.service.PaymentGatewayService;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class PaymentGatewayAdapter implements PaymentServicePort {

    private final PaymentGatewayService paymentGatewayService;

    public PaymentGatewayAdapter(PaymentGatewayService paymentGatewayService) {
        this.paymentGatewayService = paymentGatewayService;
    }

    @Override
    public PayoutResolution checkStatus(UUID payoutId, String externalReference) {
        // Converte a chamada para o serviço de infraestrutura existente
        return paymentGatewayService.verifyPixStatus(externalReference);
    }
}
