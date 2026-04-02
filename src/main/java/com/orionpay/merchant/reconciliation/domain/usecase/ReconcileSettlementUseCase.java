package com.orionpay.merchant.reconciliation.domain.usecase;

import com.orionpay.merchant.reconciliation.domain.entity.SettlementEntry;
import java.util.UUID;

public interface ReconcileSettlementUseCase {
    SettlementEntry execute(UUID settlementId);
}
