package com.orionpay.merchant.reconciliation.infrastructure.batch;

import com.orionpay.merchant.reconciliation.domain.entity.SettlementEntry;
import com.orionpay.merchant.reconciliation.domain.usecase.ReconcileSettlementUseCase;
import lombok.extern.log4j.Log4j2;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.lang.NonNull;
@Log4j2
public class SettlementItemProcessor implements ItemProcessor<SettlementEntry, SettlementEntry> {

    private final ReconcileSettlementUseCase reconcileSettlementUseCase;

    public SettlementItemProcessor(ReconcileSettlementUseCase reconcileSettlementUseCase) {
        this.reconcileSettlementUseCase = reconcileSettlementUseCase;
    }

    @Override
    public SettlementEntry process(@NonNull SettlementEntry item) throws Exception {
        log.info("Iniciando reconciliação da entrada {} (Status atual: {}) para a transação: {}",
                     item.getId(), item.getStatus(), item.getTransactionId());
        
        // Agora o processador retorna a entidade atualizada pelo serviço de domínio
        return reconcileSettlementUseCase.execute(item.getId());
    }
}
