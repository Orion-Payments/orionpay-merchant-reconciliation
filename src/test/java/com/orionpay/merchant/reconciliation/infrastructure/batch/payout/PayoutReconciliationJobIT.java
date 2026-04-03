package com.orionpay.merchant.reconciliation.infrastructure.batch.payout;

import com.orionpay.merchant.reconciliation.domain.entity.PayoutResolution;
import com.orionpay.merchant.reconciliation.domain.service.PaymentGatewayService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@SpringBootTest
@Testcontainers
class PayoutReconciliationJobIT {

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
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "update");
    }

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PayoutReconciliationJob zelador;

    @MockBean
    private PaymentGatewayService paymentGatewayService;

    @BeforeEach
    void setUp() {
        jdbcTemplate.execute("TRUNCATE TABLE accounting.payout CASCADE");
    }

    @Test
    void testPayoutReconciliationFlow() {
        // 1. Setup: Criar 4 cenários de Payout
        UUID idPaid = UUID.randomUUID();
        UUID idRejected = UUID.randomUUID();
        UUID idNotFound = UUID.randomUUID();
        UUID idTooRecent = UUID.randomUUID();

        // Payout 1: Confirmado pelo banco
        insertPayout(idPaid, "REF-PAID", "WAITING_BANK_CONFIRMATION", LocalDateTime.now().minusMinutes(10));
        when(paymentGatewayService.verifyPixStatus("REF-PAID")).thenReturn(PayoutResolution.STATUS_PAID);

        // Payout 2: Rejeitado pelo banco
        insertPayout(idRejected, "REF-REJECTED", "WAITING_BANK_CONFIRMATION", LocalDateTime.now().minusMinutes(10));
        when(paymentGatewayService.verifyPixStatus("REF-REJECTED")).thenReturn(PayoutResolution.STATUS_REJECTED);

        // Payout 3: Não encontrado (falha no envio)
        insertPayout(idNotFound, "REF-NONE", "WAITING_BANK_CONFIRMATION", LocalDateTime.now().minusMinutes(10));
        when(paymentGatewayService.verifyPixStatus("REF-NONE")).thenReturn(PayoutResolution.STATUS_NOT_FOUND);

        // Payout 4: Muito recente (criado agora) - Não deve ser processado pelo zelador
        insertPayout(idTooRecent, "REF-RECENT", "WAITING_BANK_CONFIRMATION", LocalDateTime.now());

        // 2. Execução: Rodar o Zelador manualmente
        zelador.run();

        // 3. Validações
        
        // Payout 1 deve ser SUCCESS
        String statusPaid = jdbcTemplate.queryForObject("SELECT status FROM accounting.payout WHERE id = ?", String.class, idPaid);
        assertEquals("SUCCESS", statusPaid);

        // Payout 2 deve ser FAILED
        String statusRejected = jdbcTemplate.queryForObject("SELECT status FROM accounting.payout WHERE id = ?", String.class, idRejected);
        assertEquals("FAILED", statusRejected);

        // Payout 3 deve ser FAILED (Estornado)
        String statusNotFound = jdbcTemplate.queryForObject("SELECT status FROM accounting.payout WHERE id = ?", String.class, idNotFound);
        assertEquals("FAILED", statusNotFound);

        // Payout 4 deve CONTINUAR como WAITING (Proteção de 2 minutos)
        String statusRecent = jdbcTemplate.queryForObject("SELECT status FROM accounting.payout WHERE id = ?", String.class, idTooRecent);
        assertEquals("WAITING_BANK_CONFIRMATION", statusRecent);
    }

    private void insertPayout(UUID id, String ref, String status, LocalDateTime createdAt) {
        jdbcTemplate.update("INSERT INTO accounting.payout (id, amount, merchant_id, pix_key, status, external_reference, created_at, updated_at) " +
                "VALUES (?, 10.00, ?, 'pix-key', ?, ?, ?, ?)", 
                id, UUID.randomUUID(), status, ref, createdAt, createdAt);
    }
}
