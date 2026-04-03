package com.orionpay.merchant.reconciliation.infrastructure.batch.payout;

import com.orionpay.merchant.reconciliation.domain.entity.Payout;
import com.orionpay.merchant.reconciliation.domain.entity.PayoutResolution;

/**
 * Comando que agrupa o Payout original com a resolução obtida 
 * para ser processado no Writer.
 */
public class PayoutResolutionCommand {
    private final Payout payout;
    private final PayoutResolution resolution;

    public PayoutResolutionCommand(Payout payout, PayoutResolution resolution) {
        this.payout = payout;
        this.resolution = resolution;
    }

    public Payout getPayout() { return payout; }
    public PayoutResolution getResolution() { return resolution; }
}
