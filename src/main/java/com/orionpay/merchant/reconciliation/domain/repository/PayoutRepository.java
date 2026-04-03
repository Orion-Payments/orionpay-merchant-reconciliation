package com.orionpay.merchant.reconciliation.domain.repository;

import com.orionpay.merchant.reconciliation.domain.entity.Payout;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface PayoutRepository {
    List<Payout> findPendingReconciliation(String status, LocalDateTime cutoffTime);
    Payout findById(UUID id);
    void save(Payout payout);
}
