package com.orionpay.merchant.reconciliation.domain.port;

import com.orionpay.merchant.reconciliation.domain.entity.PayoutResolution;
import java.util.UUID;

public interface PaymentServicePort {
    PayoutResolution checkStatus(UUID payoutId, String externalReference);
}
