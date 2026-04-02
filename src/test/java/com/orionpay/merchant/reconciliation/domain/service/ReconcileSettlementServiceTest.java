package com.orionpay.merchant.reconciliation.domain.service;

import com.orionpay.merchant.reconciliation.domain.entity.SettlementEntry;
import com.orionpay.merchant.reconciliation.domain.enums.SettlementStatus;
import com.orionpay.merchant.reconciliation.domain.repository.SettlementRepository;
import com.orionpay.merchant.reconciliation.domain.usecase.ProcessAccountingUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReconcileSettlementServiceTest {

    @Mock
    private SettlementRepository settlementRepository;

    @Mock
    private ProcessAccountingUseCase processAccountingUseCase;

    @InjectMocks
    private ReconcileSettlementService reconcileSettlementService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void execute_WhenSettlementExistsAndNoLedgerEntry_ShouldProcessAccountingAndSetScheduled() {
        UUID settlementId = UUID.randomUUID();
        UUID transactionId = UUID.randomUUID();
        SettlementEntry settlement = new SettlementEntry();
        settlement.setId(settlementId);
        settlement.setTransactionId(transactionId);
        settlement.setStatus(SettlementStatus.PENDING);
        settlement.setRetryCount(0);

        when(settlementRepository.findById(settlementId)).thenReturn(settlement);
        when(settlementRepository.existsLedgerEntryForTransaction(transactionId)).thenReturn(false);

        SettlementEntry result = reconcileSettlementService.execute(settlementId);

        assertEquals(SettlementStatus.SCHEDULED, result.getStatus());
        verify(processAccountingUseCase, times(1)).execute(transactionId);
        verify(settlementRepository, times(1)).save(settlement);
    }

    @Test
    void execute_WhenSettlementExistsAndLedgerEntryExists_ShouldNotProcessAccountingAndSetScheduled() {
        UUID settlementId = UUID.randomUUID();
        UUID transactionId = UUID.randomUUID();
        SettlementEntry settlement = new SettlementEntry();
        settlement.setId(settlementId);
        settlement.setTransactionId(transactionId);
        settlement.setStatus(SettlementStatus.PENDING);
        settlement.setRetryCount(0);

        when(settlementRepository.findById(settlementId)).thenReturn(settlement);
        when(settlementRepository.existsLedgerEntryForTransaction(transactionId)).thenReturn(true);

        SettlementEntry result = reconcileSettlementService.execute(settlementId);

        assertEquals(SettlementStatus.SCHEDULED, result.getStatus());
        verify(processAccountingUseCase, never()).execute(transactionId);
        verify(settlementRepository, times(1)).save(settlement);
    }

    @Test
    void execute_WhenProcessingFails_ShouldIncrementRetryCountAndThrowException() {
        UUID settlementId = UUID.randomUUID();
        UUID transactionId = UUID.randomUUID();
        SettlementEntry settlement = new SettlementEntry();
        settlement.setId(settlementId);
        settlement.setTransactionId(transactionId);
        settlement.setStatus(SettlementStatus.PENDING);
        settlement.setRetryCount(0);

        when(settlementRepository.findById(settlementId)).thenReturn(settlement);
        when(settlementRepository.existsLedgerEntryForTransaction(transactionId)).thenReturn(false);
        doThrow(new RuntimeException("Database error")).when(processAccountingUseCase).execute(transactionId);

        assertThrows(RuntimeException.class, () -> reconcileSettlementService.execute(settlementId));

        assertEquals(1, settlement.getRetryCount());
        assertEquals(SettlementStatus.PENDING, settlement.getStatus());
        verify(settlementRepository, times(1)).save(settlement);
    }

    @Test
    void execute_WhenProcessingFailsForThirdTime_ShouldSetStatusToFailed() {
        UUID settlementId = UUID.randomUUID();
        UUID transactionId = UUID.randomUUID();
        SettlementEntry settlement = new SettlementEntry();
        settlement.setId(settlementId);
        settlement.setTransactionId(transactionId);
        settlement.setStatus(SettlementStatus.PENDING);
        settlement.setRetryCount(2);

        when(settlementRepository.findById(settlementId)).thenReturn(settlement);
        when(settlementRepository.existsLedgerEntryForTransaction(transactionId)).thenReturn(false);
        doThrow(new RuntimeException("Database error")).when(processAccountingUseCase).execute(transactionId);

        assertThrows(RuntimeException.class, () -> reconcileSettlementService.execute(settlementId));

        assertEquals(3, settlement.getRetryCount());
        assertEquals(SettlementStatus.FAILED, settlement.getStatus());
        verify(settlementRepository, times(1)).save(settlement);
    }

    @Test
    void execute_WhenSettlementNotFound_ShouldThrowIllegalArgumentException() {
        UUID settlementId = UUID.randomUUID();
        when(settlementRepository.findById(settlementId)).thenReturn(null);

        assertThrows(IllegalArgumentException.class, () -> reconcileSettlementService.execute(settlementId));
    }
}
