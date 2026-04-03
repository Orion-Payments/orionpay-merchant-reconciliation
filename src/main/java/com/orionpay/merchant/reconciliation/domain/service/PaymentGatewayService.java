package com.orionpay.merchant.reconciliation.domain.service;

import com.orionpay.merchant.reconciliation.domain.entity.PayoutResolution;
import org.springframework.stereotype.Service;

/**
 * Serviço mock para simular a comunicação com um gateway de pagamento externo.
 * Em um cenário real, este seria um cliente HTTP para uma API externa.
 */
@Service
public class PaymentGatewayService {

    public PayoutResolution verifyPixStatus(String externalReference) {
        // Simulação: Em um cenário real, faria uma chamada HTTP para o banco/gateway
        // Para o teste, vamos simular alguns resultados
        if (externalReference == null || externalReference.isEmpty()) {
            return PayoutResolution.STATUS_NOT_FOUND;
        }
        if (externalReference.endsWith("PAID")) {
            return PayoutResolution.STATUS_PAID;
        }
        if (externalReference.endsWith("REJECTED")) {
            return PayoutResolution.STATUS_REJECTED;
        }
        // Default para NOT_FOUND se não for um dos casos acima
        return PayoutResolution.STATUS_NOT_FOUND;
    }
}
