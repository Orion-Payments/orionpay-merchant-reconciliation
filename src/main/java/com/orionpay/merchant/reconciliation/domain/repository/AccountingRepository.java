package com.orionpay.merchant.reconciliation.domain.repository;

import com.orionpay.merchant.reconciliation.domain.entity.Journal;
import com.orionpay.merchant.reconciliation.domain.entity.LedgerAccount;
import com.orionpay.merchant.reconciliation.domain.entity.LedgerEntry;
import java.util.UUID;

public interface AccountingRepository {
    void saveJournal(Journal journal);
    void saveLedgerEntry(LedgerEntry ledgerEntry);
    LedgerAccount findMerchantAccountId(UUID merchantId);
    LedgerAccount findCompanyRevenueAccountId();
    boolean existsByTypeAndCorrelationId(String type, UUID correlationId);
    LedgerAccount findAccountIdByMerchantId(UUID merchantId); // Novo método necessário para WithdrawMoneyService
}
