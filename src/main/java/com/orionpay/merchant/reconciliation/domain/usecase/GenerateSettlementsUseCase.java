package com.orionpay.merchant.reconciliation.domain.usecase;

import com.orionpay.merchant.reconciliation.domain.entity.Transaction;

public interface GenerateSettlementsUseCase {
    void execute(Transaction transaction);
}
