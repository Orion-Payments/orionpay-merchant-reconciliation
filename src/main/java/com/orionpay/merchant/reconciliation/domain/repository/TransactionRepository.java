package com.orionpay.merchant.reconciliation.domain.repository;

import com.orionpay.merchant.reconciliation.domain.entity.Transaction;
import java.util.UUID;

public interface TransactionRepository {
    Transaction findById(UUID transactionId);
}
