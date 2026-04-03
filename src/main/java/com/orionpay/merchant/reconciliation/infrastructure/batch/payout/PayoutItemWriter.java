package com.orionpay.merchant.reconciliation.infrastructure.batch.payout;

import com.orionpay.merchant.reconciliation.domain.entity.Payout;
import com.orionpay.merchant.reconciliation.domain.entity.PayoutResolution;
import com.orionpay.merchant.reconciliation.domain.usecase.WithdrawMoneyUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.item.Chunk;
import org.springframework.batch.item.ItemWriter;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;

/**
 * Writer que delega as ações finais para o UseCase de domínio, 
 * garantindo o cumprimento das regras de negócio do Zelador.
 */
@Component
public class PayoutItemWriter implements ItemWriter<PayoutResolutionCommand> {

    private static final Logger logger = LoggerFactory.getLogger(PayoutItemWriter.class);
    private final WithdrawMoneyUseCase withdrawMoneyUseCase;

    public PayoutItemWriter(WithdrawMoneyUseCase withdrawMoneyUseCase) {
        this.withdrawMoneyUseCase = withdrawMoneyUseCase;
    }

    @Override
    public void write(@NonNull Chunk<? extends PayoutResolutionCommand> chunk) throws Exception {
        for (PayoutResolutionCommand command : chunk) {
            Payout payout = command.getPayout();
            PayoutResolution resolution = command.getResolution();
            
            logger.info("Iniciando reconciliação para Payout ID: {}", payout.getId());

            try {
                if (resolution == PayoutResolution.STATUS_PAID) {
                    withdrawMoneyUseCase.confirmPayout(payout, "RECONCILIATION");
                } else if (resolution == PayoutResolution.STATUS_REJECTED) {
                    withdrawMoneyUseCase.failPayout(payout, "RECONCILIATION", "Rejeitado pelo Banco");
                } else {
                    withdrawMoneyUseCase.failPayout(payout, "RECONCILIATION", "Saque não encontrado no banco (Estorno de segurança)");
                }
            } catch (Exception e) {
                logger.error("Erro ao processar reconciliação individual do Payout ID: {}", payout.getId(), e);
                // Não relançamos aqui para que o Writer continue processando os outros itens do chunk
            }
        }
    }
}
