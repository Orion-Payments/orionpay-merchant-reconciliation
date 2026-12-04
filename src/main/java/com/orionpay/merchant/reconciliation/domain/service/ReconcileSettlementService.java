package com.orionpay.merchant.reconciliation.domain.service;

import com.orionpay.merchant.reconciliation.domain.entity.SettlementEntry;
import com.orionpay.merchant.reconciliation.domain.enums.SettlementStatus;
import com.orionpay.merchant.reconciliation.domain.repository.SettlementRepository;
import com.orionpay.merchant.reconciliation.domain.usecase.ReconcileSettlementUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Reconciliar = colocar a parcela PENDING na agenda (SCHEDULED). Não move dinheiro.
 *
 * O saldo do lojista é só dinheiro liberado (ADR 0001, orionpay-merchant-service): quem credita a parcela no
 * ledger é o orionpay.merchant.settlement, no vencimento, uma parcela por vez (CREDIT:&lt;id da parcela&gt;).
 * Antes este serviço lançava "Crédito de venda líquida" com o líquido da venda inteira já na reconciliação,
 * o que antecipava o saldo e duplicava o crédito quando a parcela vencia.
 */
@Log4j2
@Service
@RequiredArgsConstructor
public class ReconcileSettlementService implements ReconcileSettlementUseCase {

    private final SettlementRepository settlementRepository;


    @Override
    @Transactional
    public SettlementEntry execute(UUID settlementId) {
        SettlementEntry settlement = settlementRepository.findById(settlementId);
        if (settlement == null) {
            throw new IllegalArgumentException("Entrada de liquidação não encontrada: " + settlementId);
        }

        try {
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
                // Volta para PENDING: SCHEDULED só vale se a gravação acima deu certo.
                settlement.setStatus(SettlementStatus.PENDING);
                log.warn("Falha temporária na reconciliação {}. Tentativa {}.", settlementId, settlement.getRetryCount());
            }

            settlement.setUpdatedAt(LocalDateTime.now());
            settlementRepository.save(settlement);
            throw e;
        }
    }
}
