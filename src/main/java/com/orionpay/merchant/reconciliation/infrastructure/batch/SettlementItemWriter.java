package com.orionpay.merchant.reconciliation.infrastructure.batch;

import com.orionpay.merchant.reconciliation.domain.entity.SettlementEntry;
import com.orionpay.merchant.reconciliation.domain.repository.SettlementRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.item.Chunk;
import org.springframework.batch.item.ItemWriter;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;

@Component
public class SettlementItemWriter implements ItemWriter<SettlementEntry> {

    private static final Logger logger = LoggerFactory.getLogger(SettlementItemWriter.class);
    private final SettlementRepository settlementRepository;

    public SettlementItemWriter(SettlementRepository settlementRepository) {
        this.settlementRepository = settlementRepository;
    }

    @Override
    public void write(@NonNull Chunk<? extends SettlementEntry> chunk) throws Exception {
        // No Spring Batch, o Writer é onde a transação do banco de dados do chunk é consolidada.
        // Ao final do loop, o transactionManager fará o commit.
        for (SettlementEntry item : chunk) {
            try {
                // Sincronização explícita final no banco
                settlementRepository.save(item);
                
                logger.info("Liquidação reconciliada e gravada: ID {} | Status: {}", 
                             item.getId(), item.getStatus());
            } catch (Exception e) {
                logger.error("Falha ao gravar reconciliação final para o item {}: {}", item.getId(), e.getMessage());
                throw e;
            }
        }
    }
}
