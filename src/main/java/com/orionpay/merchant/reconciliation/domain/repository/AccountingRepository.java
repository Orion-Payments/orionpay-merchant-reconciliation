package com.orionpay.merchant.reconciliation.domain.repository;

import com.orionpay.merchant.reconciliation.domain.entity.Journal;
import com.orionpay.merchant.reconciliation.domain.entity.LedgerEntry;
import java.util.UUID;

public interface AccountingRepository {
    void saveJournal(Journal journal);
    void saveLedgerEntry(LedgerEntry ledgerEntry);
    UUID findMerchantAccountId(UUID merchantId);
    UUID findCompanyRevenueAccountId(); // OrionPay Revenue Account
}
