package com.orionpay.merchant.reconciliation.domain.service;

import com.orionpay.merchant.reconciliation.domain.entity.SettlementEntry;
import com.orionpay.merchant.reconciliation.domain.enums.SettlementStatus;
import com.orionpay.merchant.reconciliation.domain.repository.SettlementRepository;
import com.orionpay.merchant.reconciliation.domain.usecase.ProcessAccountingUseCase;
import com.orionpay.merchant.reconciliation.domain.usecase.ReconcileSettlementUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Log4j2
@Service
@RequiredArgsConstructor
public class ReconcileSettlementService implements ReconcileSettlementUseCase {

    private final SettlementRepository settlementRepository;
    private final ProcessAccountingUseCase processAccountingUseCase;


    @Override
    @Transactional
    public SettlementEntry execute(UUID settlementId) {
        SettlementEntry settlement = settlementRepository.findById(settlementId);
        if (settlement == null) {
            throw new IllegalArgumentException("Entrada de liquidação não encontrada: " + settlementId);
        }

        try {
            if (!settlementRepository.existsLedgerEntryForTransaction(settlement.getTransactionId())) {
                processAccountingUseCase.execute(settlement.getTransactionId());
            }
            settlement.setStatus(SettlementStatus.SCHEDULED);
            settlement.setUpdatedAt(LocalDateTime.now());
            settlementRepository.save(settlement);

            return settlement; // Retornamos a entidade atualizada para o Processor
        } catch (Exception e) {
            int currentRetry = settlement.getRetryCount() != null ? settlement.getRetryCount() : 0;
            settlement.setRetryCount(currentRetry + 1);

            if (settlement.getRetryCount() >= 3) {
                settlement.setStatus(SettlementStatus.FAILED);
                log.error("Falha definitiva na reconciliação {}. Status alterado para FAILED.", settlementId);
            } else {
                log.warn("Falha temporária na reconciliação {}. Tentativa {}.", settlementId, settlement.getRetryCount());
            }

            settlement.setUpdatedAt(LocalDateTime.now());
            settlementRepository.save(settlement);
            throw e;
        }
    }
}
