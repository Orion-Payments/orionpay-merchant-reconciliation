package com.orionpay.merchant.reconciliation.domain.service;

import com.orionpay.merchant.reconciliation.domain.entity.SettlementEntry;
import com.orionpay.merchant.reconciliation.domain.enums.SettlementStatus;
import com.orionpay.merchant.reconciliation.domain.repository.SettlementRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Reconciliar = colocar a parcela na agenda (PENDING → SCHEDULED). Não move dinheiro.
 * O saldo do lojista é só dinheiro liberado (ADR 0001 do merchant-service): quem credita a parcela no ledger
 * é o orionpay.merchant.settlement, no vencimento. Antes daqui saía um "Crédito de venda líquida" com o valor
 * líquido da venda inteira no momento da reconciliação.
 */
class ReconcileSettlementServiceTest {

    @Mock
    private SettlementRepository settlementRepository;

    private ReconcileSettlementService reconcileSettlementService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        reconcileSettlementService = new ReconcileSettlementService(settlementRepository);
    }

    private SettlementEntry pending(UUID id, int retryCount) {
        SettlementEntry settlement = new SettlementEntry();
        settlement.setId(id);
        settlement.setTransactionId(UUID.randomUUID());
        settlement.setStatus(SettlementStatus.PENDING);
        settlement.setRetryCount(retryCount);
        return settlement;
    }

    @Test
    void execute_ShouldScheduleSettlement_WithoutTouchingLedger() {
        UUID settlementId = UUID.randomUUID();
        SettlementEntry settlement = pending(settlementId, 0);
        when(settlementRepository.findById(settlementId)).thenReturn(settlement);

        SettlementEntry result = reconcileSettlementService.execute(settlementId);

        assertEquals(SettlementStatus.SCHEDULED, result.getStatus());
        verify(settlementRepository).findById(settlementId);
        verify(settlementRepository).save(settlement);
        verifyNoMoreInteractions(settlementRepository); // nenhuma consulta/escrita de ledger
    }

    @Test
    void execute_WhenSaveFails_ShouldIncrementRetryCountKeepPendingAndRethrow() {
        UUID settlementId = UUID.randomUUID();
        SettlementEntry settlement = pending(settlementId, 0);
        when(settlementRepository.findById(settlementId)).thenReturn(settlement);
        doThrow(new RuntimeException("Database error")).doNothing().when(settlementRepository).save(settlement);

        assertThrows(RuntimeException.class, () -> reconcileSettlementService.execute(settlementId));

        assertEquals(1, settlement.getRetryCount());
        assertEquals(SettlementStatus.PENDING, settlement.getStatus());
    }

    @Test
    void execute_WhenSaveFailsForThirdTime_ShouldSetStatusToFailed() {
        UUID settlementId = UUID.randomUUID();
        SettlementEntry settlement = pending(settlementId, 2);
        when(settlementRepository.findById(settlementId)).thenReturn(settlement);
        doThrow(new RuntimeException("Database error")).doNothing().when(settlementRepository).save(settlement);

        assertThrows(RuntimeException.class, () -> reconcileSettlementService.execute(settlementId));

        assertEquals(3, settlement.getRetryCount());
        assertEquals(SettlementStatus.FAILED, settlement.getStatus());
    }

    @Test
    void execute_WhenSettlementNotFound_ShouldThrowIllegalArgumentException() {
        UUID settlementId = UUID.randomUUID();
        when(settlementRepository.findById(settlementId)).thenReturn(null);

        assertThrows(IllegalArgumentException.class, () -> reconcileSettlementService.execute(settlementId));
    }
}
