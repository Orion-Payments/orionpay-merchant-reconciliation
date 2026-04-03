package com.orionpay.merchant.reconciliation.domain.usecase;

import com.orionpay.merchant.reconciliation.domain.entity.Payout;

public interface WithdrawMoneyUseCase {
    void confirmPayout(Payout payout, String source);
    void failPayout(Payout payout, String source, String reason);
}
