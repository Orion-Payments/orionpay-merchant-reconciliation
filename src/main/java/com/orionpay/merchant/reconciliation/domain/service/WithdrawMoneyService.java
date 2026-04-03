package com.orionpay.merchant.reconciliation.domain.service;

import com.orionpay.merchant.reconciliation.domain.entity.Journal;
import com.orionpay.merchant.reconciliation.domain.entity.LedgerAccount;
import com.orionpay.merchant.reconciliation.domain.entity.LedgerEntry;
import com.orionpay.merchant.reconciliation.domain.entity.Payout;
import com.orionpay.merchant.reconciliation.domain.repository.AccountingRepository;
import com.orionpay.merchant.reconciliation.domain.repository.PayoutRepository;
import com.orionpay.merchant.reconciliation.domain.usecase.WithdrawMoneyUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class WithdrawMoneyService implements WithdrawMoneyUseCase {

    private static final Logger logger = LoggerFactory.getLogger(WithdrawMoneyService.class);
    private final PayoutRepository payoutRepository;
    private final AccountingRepository accountingRepository;

    public WithdrawMoneyService(PayoutRepository payoutRepository, AccountingRepository accountingRepository) {
        this.payoutRepository = payoutRepository;
        this.accountingRepository = accountingRepository;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public void confirmPayout(Payout payout, String source) {
        logger.info("[DOMAIN] Iniciando persistência de confirmação para Payout ID: {} (Fonte: {})", payout.getId(), source);

        try {
            // 1. Atualizar status do Payout
            payout.setStatus("COMPLETED");
            payout.setCompletedAt(LocalDateTime.now());
            payout.setUpdatedAt(LocalDateTime.now());
            payoutRepository.save(payout);

            // 2. Verificar idempotência no Ledger
            boolean hasLedger = accountingRepository.existsByTypeAndCorrelationId("WITHDRAWAL_COMPLETED", payout.getId());

            if (!hasLedger) {
                logger.info("[DOMAIN] Gravando registro WITHDRAWAL_COMPLETED no banco para Payout {}.", payout.getId());
                
                // Executar a criação do Ledger dentro da mesma transação
                Journal journal = new Journal();
                journal.setDescription("Conclusão de Saque - Reconciliador");
                journal.setReferenceId(payout.getId());
                journal.setReferenceType("PAYOUT");
                accountingRepository.saveJournal(journal);

                LedgerAccount accountId = accountingRepository.findAccountIdByMerchantId(payout.getMerchantId());

                LedgerEntry entry = new LedgerEntry();
                entry.setId(UUID.randomUUID());
                entry.setJournal(journal);
                entry.setAccount(accountId);
                entry.setAmount(payout.getAmount());
                entry.setType("WITHDRAWAL_COMPLETED");
                entry.setDescription("Baixa definitiva de Saque - ID: " + payout.getId());
                entry.setCorrelationId(payout.getId());
                entry.setCreatedAt(LocalDateTime.now());
                entry.setAvailableAt(LocalDateTime.now());
                entry.setVersion(0L);

                accountingRepository.saveLedgerEntry(entry);
                logger.info("[DOMAIN] Sucesso: Registro WITHDRAWAL_COMPLETED persistido no banco.");
            } else {
                logger.warn("[DOMAIN] Registro contábil já existe. Nenhuma ação necessária para Payout {}.", payout.getId());
            }
        } catch (Exception e) {
            logger.error("[DOMAIN] Erro fatal ao persistir dados contábeis para Payout {}: {}", payout.getId(), e.getMessage());
            throw e; // Relançar para garantir o ROLLBACK se algo falhar no meio
        }
    }

    @Override
    @Transactional
    public void failPayout(Payout payout, String source, String reason) {
        payout.setStatus("FAILED");
        payout.setUpdatedAt(LocalDateTime.now());
        payoutRepository.save(payout);
    }
}
