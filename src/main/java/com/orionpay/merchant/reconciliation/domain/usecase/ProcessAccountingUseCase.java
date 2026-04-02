package com.orionpay.merchant.reconciliation.domain.usecase;

import java.util.UUID;

public interface ProcessAccountingUseCase {
    void execute(UUID transactionId);
}

