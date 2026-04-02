package com.orionpay.merchant.reconciliation.infrastructure.batch;

import com.orionpay.merchant.reconciliation.domain.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.net.ConnectException;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettlementSkipPolicyTest {

    private SettlementSkipPolicy settlementSkipPolicy;

    @BeforeEach
    void setUp() {
        settlementSkipPolicy = new SettlementSkipPolicy();
    }

    @Test
    void shouldSkip_WhenBusinessException_ShouldReturnTrue() {
        assertTrue(settlementSkipPolicy.shouldSkip(new BusinessException("Error"), 1));
    }

    @Test
    void shouldSkip_WhenConnectException_ShouldReturnTrue() {
        assertTrue(settlementSkipPolicy.shouldSkip(new ConnectException("Timeout"), 1));
    }

    @Test
    void shouldSkip_WhenDataAccessException_ShouldReturnFalse() {
        assertFalse(settlementSkipPolicy.shouldSkip(new DataIntegrityViolationException("Constraint"), 1));
    }

    @Test
    void shouldSkip_WhenLimitExceeded_ShouldReturnFalse() {
        assertFalse(settlementSkipPolicy.shouldSkip(new BusinessException("Error"), 100));
    }

    @Test
    void shouldSkip_WhenUnknownException_ShouldReturnTrue() {
        assertTrue(settlementSkipPolicy.shouldSkip(new RuntimeException("Unknown"), 1));
    }
}
