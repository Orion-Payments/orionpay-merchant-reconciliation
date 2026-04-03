package com.orionpay.merchant.reconciliation.infrastructure.batch.integration;

import com.orionpay.merchant.reconciliation.domain.usecase.ReconcileSettlementUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.*;
import org.springframework.batch.test.JobLauncherTestUtils;
import org.springframework.batch.test.context.SpringBatchTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringBatchTest
@SpringBootTest
@Testcontainers
class SpringBatchRestartIT {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:15-alpine")
            .withDatabaseName("orion_payments")
            .withUsername("postgres")
            .withPassword("admin")
            .withInitScript("init-schemas.sql");

    @DynamicPropertySource
    static void setProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.batch.jdbc.initialize-schema", () -> "always");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "update");
    }

    @Autowired
    private JobLauncherTestUtils jobLauncherTestUtils;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockBean
    private ReconcileSettlementUseCase reconcileSettlementUseCase;

    @BeforeEach
    void cleanUp() {
        jdbcTemplate.execute("TRUNCATE TABLE ops.settlement_entry CASCADE");
        jdbcTemplate.execute("TRUNCATE TABLE accounting.ledger_entry CASCADE");
        jdbcTemplate.execute("TRUNCATE TABLE accounting.journal CASCADE");

        for (int i = 0; i < 100; i++) {
            jdbcTemplate.update("INSERT INTO ops.settlement_entry (id, transaction_id, status, retry_count, created_at, amount, mdr_amount, net_amount, expected_settlement_date) " +
                    "VALUES (?, ?, 'PENDING', 0, ?, 100.0, 5.0, 95.0, ?)", 
                    UUID.randomUUID(), UUID.randomUUID(), LocalDateTime.now().minusMinutes(20), LocalDateTime.now().plusDays(1));
        }
    }

    @Test
    void testJobRestartAndIdempotency() throws Exception {
        AtomicInteger count = new AtomicInteger(0);

        // 1. Simular falha no item 51 (dentro do chunk 6)
        doAnswer(invocation -> {
            int current = count.incrementAndGet();
            if (current == 51) {
                throw new RuntimeException("Falha Catastrófica");
            }
            UUID id = invocation.getArgument(0);
            // IMPORTANTE: Simulamos o comportamento do UseCase que atualiza o banco
            jdbcTemplate.update("UPDATE ops.settlement_entry SET status = 'SCHEDULED' WHERE id = ?", id);
            jdbcTemplate.update("INSERT INTO accounting.ledger_entry (id, correlation_id) VALUES (?, ?)", UUID.randomUUID(), id);
            return null;
        }).when(reconcileSettlementUseCase).execute(any(UUID.class));

        JobParameters jobParameters = new JobParametersBuilder()
                .addLong("run.id", System.currentTimeMillis())
                .toJobParameters();

        // Primeira Execução - Deve Falhar no item 51
        JobExecution firstExecution = jobLauncherTestUtils.launchJob(jobParameters);
        assertEquals(ExitStatus.FAILED.getExitCode(), firstExecution.getExitStatus().getExitCode());

        // O Job parou no item 51. Com chunk de 10:
        // Chunk 1 (1-10): Comitado
        // Chunk 2 (11-20): Comitado
        // Chunk 3 (21-30): Comitado
        // Chunk 4 (31-40): Comitado
        // Chunk 5 (41-50): Comitado
        // Chunk 6 (51-60): Falhou no 51 -> ROLLBACK de todo o chunk 6.
        // Logo, exatamente 50 itens devem estar SCHEDULED no banco de forma persistente.
        
        Integer scheduledCountAfterFail = jdbcTemplate.queryForObject("SELECT count(*) FROM ops.settlement_entry WHERE status = 'SCHEDULED'", Integer.class);
        assertEquals(50, scheduledCountAfterFail, "Deveriam existir 50 itens processados e comitados antes da falha.");

        // 2. Recuperação (Restart)
        reset(reconcileSettlementUseCase);
        AtomicInteger restartCount = new AtomicInteger(0);
        doAnswer(invocation -> {
            restartCount.incrementAndGet();
            UUID id = invocation.getArgument(0);
            jdbcTemplate.update("UPDATE ops.settlement_entry SET status = 'SCHEDULED' WHERE id = ?", id);
            jdbcTemplate.update("INSERT INTO accounting.ledger_entry (id, correlation_id) VALUES (?, ?)", UUID.randomUUID(), id);
            return null;
        }).when(reconcileSettlementUseCase).execute(any(UUID.class));

        // REINICIAR: O Spring Batch detecta a falha e retoma a partir do chunk 6 (item 51)
        JobExecution secondExecution = jobLauncherTestUtils.launchJob(jobParameters);
        assertEquals(ExitStatus.COMPLETED.getExitCode(), secondExecution.getExitStatus().getExitCode());

        // Asserção: O UseCase só deve ser chamado para os itens restantes (51 a 100)
        assertEquals(50, restartCount.get(), "O Job deveria ter reiniciado do item 51 e processado apenas 50 registros.");

        // Validação Final: Todos os 100 SCHEDULED e 100 Lançamentos no Ledger
        Integer totalScheduled = jdbcTemplate.queryForObject("SELECT count(*) FROM ops.settlement_entry WHERE status = 'SCHEDULED'", Integer.class);
        assertEquals(100, totalScheduled);

        Integer totalLedger = jdbcTemplate.queryForObject("SELECT count(*) FROM accounting.ledger_entry", Integer.class);
        assertEquals(100, totalLedger, "Garantia de que nenhum item foi processado/contabilizado duas vezes.");
    }
}
