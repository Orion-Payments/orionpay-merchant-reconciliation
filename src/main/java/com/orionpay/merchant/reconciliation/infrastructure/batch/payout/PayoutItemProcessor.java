package com.orionpay.merchant.reconciliation.infrastructure.batch.payout;

import com.orionpay.merchant.reconciliation.domain.entity.Payout;
import com.orionpay.merchant.reconciliation.domain.entity.PayoutResolution;
import com.orionpay.merchant.reconciliation.domain.service.PaymentGatewayService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.lang.NonNull;

/**
 * ItemProcessor responsável por consultar o status externo do saque 
 * com o banco ou gateway de pagamento (Zelador de Saques).
 */
public class PayoutItemProcessor implements ItemProcessor<Payout, PayoutResolutionCommand> {

    private static final Logger logger = LoggerFactory.getLogger(PayoutItemProcessor.class);
    private final PaymentGatewayService paymentGatewayService;

    public PayoutItemProcessor(PaymentGatewayService paymentGatewayService) {
        this.paymentGatewayService = paymentGatewayService;
    }

    @Override
    public PayoutResolutionCommand process(@NonNull Payout payout) throws Exception {
        logger.debug("[PAYOUT-RECON] Verificando status externo para Payout ID: {} (Referência: {})", 
                     payout.getId(), payout.getExternalReference());

        try {
            // Chamada ao serviço externo via gateway
            PayoutResolution resolution = paymentGatewayService.verifyPixStatus(payout.getExternalReference());
            
            logger.info("[PAYOUT-RECON] Verificação externa retornou status {} para Payout ID: {}", 
                         resolution, payout.getId());
                         
            return new PayoutResolutionCommand(payout, resolution);
        } catch (Exception e) {
            logger.error("[PAYOUT-RECON] Falha na comunicação com o Gateway externo para o Payout ID: {}. SkipPolicy acionada.", 
                         payout.getId(), e);
            throw e; // Lançar para a SkipPolicy
        }
    }
}
