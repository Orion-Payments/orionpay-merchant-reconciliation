package com.orionpay.merchant.reconciliation.domain.service;

import com.orionpay.merchant.reconciliation.domain.entity.Journal;
import com.orionpay.merchant.reconciliation.domain.entity.LedgerAccount;
import com.orionpay.merchant.reconciliation.domain.entity.LedgerEntry;
import com.orionpay.merchant.reconciliation.domain.entity.Transaction;
import com.orionpay.merchant.reconciliation.domain.repository.AccountingRepository;
import com.orionpay.merchant.reconciliation.domain.repository.TransactionRepository;
import com.orionpay.merchant.reconciliation.domain.usecase.ProcessAccountingUseCase;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProcessAccountingService implements ProcessAccountingUseCase {

    private static final Logger logger = LoggerFactory.getLogger(ProcessAccountingService.class);

    private final AccountingRepository accountingRepository;
    private final TransactionRepository transactionRepository;

    @Override
    @Transactional
    public void execute(UUID transactionId) {
        logger.info("Iniciando escrituração contábil para a transação: {}", transactionId);

        Transaction transaction = transactionRepository.findById(transactionId);
        if (transaction == null) {
            throw new IllegalArgumentException("Transação não encontrada: " + transactionId);
        }

        // 1. Criar o Diário (Journal) para agrupar os lançamentos
        Journal journal = new Journal();
        journal.setDescription("Escrituração automática de transação: " + transaction.getId());
        journal.setReferenceId(transaction.getId());
        journal.setReferenceType("TRANSACTION");
        accountingRepository.saveJournal(journal);

        // 2. Lançamento de Crédito para o Lojista (Valor Líquido)
        LedgerAccount merchantAccountId = accountingRepository.findMerchantAccountId(transaction.getMerchantId());
        if (merchantAccountId == null) {
            throw new IllegalStateException("Conta contábil do lojista não encontrada.");
        }

        createLedgerEntry(
                journal,
                merchantAccountId,
                transaction.getNetAmount(),
                "CREDIT",
                "Crédito de venda líquida - Transação: " + transaction.getId(),
                transaction.getId()
        );

        // 3. Lançamento de Crédito para a OrionPay (Receita de MDR)
        BigDecimal mdrAmount = transaction.getAmount().subtract(transaction.getNetAmount());
        if (mdrAmount.compareTo(BigDecimal.ZERO) > 0) {
            LedgerAccount companyRevenueAccountId = accountingRepository.findCompanyRevenueAccountId();
            createLedgerEntry(
                    journal,
                    companyRevenueAccountId,
                    mdrAmount,
                    "CREDIT",
                    "Receita de MDR - Transação: " + transaction.getId(),
                    transaction.getId()
            );
        }

        logger.info("Escrituração contábil finalizada com sucesso para a transação: {}", transactionId);
    }

    private void createLedgerEntry(
            Journal journal,
            LedgerAccount accountId,
            BigDecimal amount,
            String type,
            String description,
            UUID correlationId
    ) {
        LedgerEntry entry = new LedgerEntry();
        entry.setId(UUID.randomUUID());
        entry.setJournal(journal);
        entry.setAccount(accountId);
        entry.setAmount(amount);
        entry.setType(type);
        entry.setDescription(description);
        entry.setCorrelationId(correlationId);
        entry.setCreatedAt(LocalDateTime.now());
        entry.setAvailableAt(LocalDateTime.now()); // Para simplificação, disponível agora -  PONTO DE ATENÇÂO
        entry.setVersion(0L);

        accountingRepository.saveLedgerEntry(entry);
    }
}
