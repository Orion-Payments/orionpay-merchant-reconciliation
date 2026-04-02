package com.orionpay.merchant.reconciliation.domain.repository;

import com.orionpay.merchant.reconciliation.domain.entity.SettlementEntry;
import java.util.UUID;

public interface SettlementRepository {
    SettlementEntry findById(UUID id);
    void save(SettlementEntry settlementEntry);
    boolean existsLedgerEntryForTransaction(UUID transactionId);
}

