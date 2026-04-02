package com.orionpay.merchant.reconciliation.infrastructure.batch;

import com.orionpay.merchant.reconciliation.domain.entity.SettlementEntry;
import com.orionpay.merchant.reconciliation.domain.usecase.ReconcileSettlementUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class SettlementItemProcessorTest {

    @Mock
    private ReconcileSettlementUseCase reconcileSettlementUseCase;

    private SettlementItemProcessor settlementItemProcessor;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        settlementItemProcessor = new SettlementItemProcessor(reconcileSettlementUseCase);
    }

    @Test
    void process_ShouldCallUseCaseAndReturnItem() throws Exception {
        UUID id = UUID.randomUUID();
        SettlementEntry entry = new SettlementEntry();
        entry.setId(id);
        
        when(reconcileSettlementUseCase.execute(id)).thenReturn(entry);

        SettlementEntry result = settlementItemProcessor.process(entry);

        assertEquals(entry, result);
        verify(reconcileSettlementUseCase, times(1)).execute(id);
    }
}
