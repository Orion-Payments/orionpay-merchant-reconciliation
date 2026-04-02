package com.orionpay.merchant.reconciliation.infrastructure.batch;

import com.orionpay.merchant.reconciliation.domain.entity.SettlementEntry;
import com.orionpay.merchant.reconciliation.domain.repository.SettlementRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.batch.item.Chunk;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class SettlementItemWriterTest {

    @Mock
    private SettlementRepository settlementRepository;

    private SettlementItemWriter settlementItemWriter;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        settlementItemWriter = new SettlementItemWriter(settlementRepository);
    }

    @Test
    void write_ShouldCallRepositorySaveForEachItemInChunk() throws Exception {
        SettlementEntry entry1 = new SettlementEntry();
        entry1.setId(UUID.randomUUID());
        SettlementEntry entry2 = new SettlementEntry();
        entry2.setId(UUID.randomUUID());
        
        Chunk<SettlementEntry> chunk = new Chunk<>(List.of(entry1, entry2));

        settlementItemWriter.write(chunk);

        verify(settlementRepository, times(1)).save(entry1);
        verify(settlementRepository, times(1)).save(entry2);
    }

    @Test
    void write_WhenRepositoryFails_ShouldThrowException() {
        SettlementEntry entry = new SettlementEntry();
        entry.setId(UUID.randomUUID());
        Chunk<SettlementEntry> chunk = new Chunk<>(List.of(entry));

        doThrow(new RuntimeException("DB Error")).when(settlementRepository).save(entry);

        assertThrows(RuntimeException.class, () -> settlementItemWriter.write(chunk));
    }
}
