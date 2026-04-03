package com.orionpay.merchant.reconciliation.domain.service;

import com.orionpay.merchant.reconciliation.domain.entity.Journal;
import com.orionpay.merchant.reconciliation.domain.entity.LedgerAccount;
import com.orionpay.merchant.reconciliation.domain.entity.LedgerEntry;
import com.orionpay.merchant.reconciliation.domain.entity.Transaction;
import com.orionpay.merchant.reconciliation.domain.repository.AccountingRepository;
import com.orionpay.merchant.reconciliation.domain.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ProcessAccountingServiceTest {

    @Mock
    private AccountingRepository accountingRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @InjectMocks
    private ProcessAccountingService processAccountingService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void execute_WhenTransactionExists_ShouldCreateJournalAndLedgerEntries() {
        UUID transactionId = UUID.randomUUID();
        UUID merchantId = UUID.randomUUID();
        LedgerAccount merchantAccountId = new LedgerAccount();
        merchantAccountId.setAccountId(UUID.randomUUID());
        LedgerAccount companyRevenueAccountId = new LedgerAccount() ;
        companyRevenueAccountId.setAccountId(UUID.randomUUID());

        Transaction transaction = new Transaction();
        transaction.setId(transactionId);
        transaction.setMerchantId(merchantId);
        transaction.setAmount(new BigDecimal("100.00"));
        transaction.setNetAmount(new BigDecimal("95.00"));

        when(transactionRepository.findById(transactionId)).thenReturn(transaction);
        when(accountingRepository.findMerchantAccountId(merchantId)).thenReturn(merchantAccountId);
        when(accountingRepository.findCompanyRevenueAccountId()).thenReturn(companyRevenueAccountId);

        processAccountingService.execute(transactionId);

        verify(accountingRepository, times(1)).saveJournal(any(Journal.class));
        verify(accountingRepository, times(2)).saveLedgerEntry(any(LedgerEntry.class));
    }

    @Test
    void execute_WhenTransactionNotFound_ShouldThrowIllegalArgumentException() {
        UUID transactionId = UUID.randomUUID();
        when(transactionRepository.findById(transactionId)).thenReturn(null);

        assertThrows(IllegalArgumentException.class, () -> processAccountingService.execute(transactionId));
    }

    @Test
    void execute_WhenMerchantAccountIdNotFound_ShouldThrowIllegalStateException() {
        UUID transactionId = UUID.randomUUID();
        UUID merchantId = UUID.randomUUID();
        Transaction transaction = new Transaction();
        transaction.setId(transactionId);
        transaction.setMerchantId(merchantId);

        when(transactionRepository.findById(transactionId)).thenReturn(transaction);
        when(accountingRepository.findMerchantAccountId(merchantId)).thenReturn(null);

        assertThrows(IllegalStateException.class, () -> processAccountingService.execute(transactionId));
    }
}
