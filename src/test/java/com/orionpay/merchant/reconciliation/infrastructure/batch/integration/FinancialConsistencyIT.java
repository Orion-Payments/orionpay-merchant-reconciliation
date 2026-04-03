package com.orionpay.merchant.reconciliation.infrastructure.batch.integration;


import com.orionpay.merchant.reconciliation.domain.entity.Transaction;
import com.orionpay.merchant.reconciliation.domain.service.SettlementService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@Testcontainers
class FinancialConsistencyIT {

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
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private SettlementService settlementService;

    @Autowired
    private JobLauncher jobLauncher;

    @Autowired
    private Job settlementReconcilerJob;

    private UUID merchantId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        jdbcTemplate.execute("TRUNCATE TABLE ops.settlement_entry CASCADE");
        jdbcTemplate.execute("TRUNCATE TABLE accounting.ledger_entry CASCADE");
        jdbcTemplate.execute("TRUNCATE TABLE accounting.journal CASCADE");
        jdbcTemplate.execute("TRUNCATE TABLE core.transaction CASCADE");
        jdbcTemplate.execute("TRUNCATE TABLE accounting.ledger_account CASCADE");

        // Criar conta contábil do lojista
        jdbcTemplate.update("INSERT INTO accounting.ledger_account (id, account_id, merchant_id, account_code, balance) " +
                "VALUES (?, ?, ?, 'MERCHANT_ACCOUNT', 0.0)", UUID.randomUUID(), UUID.randomUUID(), merchantId);
        
        // Criar conta de receita da OrionPay
        jdbcTemplate.update("INSERT INTO accounting.ledger_account (id, account_id, merchant_id, account_code, balance) " +
                "VALUES (?, ?, ?, 'REVENUE_MDR', 0.0)", UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
    }

    @Test
    void testFinancialConsistencyAndPenniesAdjustment() throws Exception {
        // 1. Setup: Transação de R$ 10,00 dividida em 3 parcelas (O Bug do Milênio)
        Transaction t1 = createTransaction(new BigDecimal("10.00"), "CREDIT_PARCELADO");
        
        // 2. Setup: 10 transações com valores quebrados
        BigDecimal[] amounts = {
            new BigDecimal("100.33"), new BigDecimal("57.89"), new BigDecimal("12.45"),
            new BigDecimal("999.99"), new BigDecimal("1.01"), new BigDecimal("45.67"),
            new BigDecimal("88.88"), new BigDecimal("23.11"), new BigDecimal("5.55"),
            new BigDecimal("150.00")
        };
        
        for (BigDecimal amount : amounts) {
            createTransaction(amount, "DEBIT");
        }

        // 3. Execução: Gerar parcelas
        // O SettlementService deve aplicar o ajuste de centavo na última parcela
        // 10.00 / 3 = 3.33 + 3.33 + 3.34
        
        // 4. Execução: Rodar o Motor de Reconciliação
        JobParameters params = new JobParametersBuilder()
                .addLong("time", System.currentTimeMillis())
                .toJobParameters();
        jobLauncher.run(settlementReconcilerJob, params);

        // --- VALIDAÇÕES DE AUDITORIA ---

        // A. Consistência de Parcelas (Soma do Bruto == Transação Original)
        validateSumOfInstallments("10.00", t1.getId());

        // B. Consistência Total (Líquido + Taxas == Bruto)
        validateAccountingEquation();

        // C. Integridade do Ledger (Saldo do Lojista == Soma dos Líquidos SCHEDULED)
        validateLedgerBalance();
    }

    private Transaction createTransaction(BigDecimal amount, String type) {
        UUID id = UUID.randomUUID();
        Transaction t = new Transaction();
        t.setId(id);
        t.setAmount(amount);
        t.setMerchantId(merchantId);
        t.setProductType(type);
        t.setNetAmount(amount.multiply(new BigDecimal("0.9701")).setScale(2, RoundingMode.HALF_UP)); // MDR 2.99%
        t.setStatus("APPROVED");

        jdbcTemplate.update("INSERT INTO core.transaction (id, amount, merchant_id, product_type, net_amount, status, created_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?)", id, amount, merchantId, type, t.getNetAmount(), "APPROVED", LocalDateTime.now().minusMinutes(20));
        
        settlementService.execute(t);
        return t;
    }

    private void validateSumOfInstallments(String expected, UUID txId) {
        BigDecimal sum = jdbcTemplate.queryForObject(
                "SELECT SUM(amount) FROM ops.settlement_entry WHERE transaction_id = ?", BigDecimal.class, txId);
        
        assertEquals(0, new BigDecimal(expected).compareTo(sum), 
                String.format("Divergência de Parcelas: Esperado [%s], Encontrado [%s].", expected, sum));
    }

    private void validateAccountingEquation() {
        BigDecimal totalGross = jdbcTemplate.queryForObject("SELECT SUM(amount) FROM core.transaction", BigDecimal.class);
        
        BigDecimal totalNet = jdbcTemplate.queryForObject("SELECT SUM(net_amount) FROM ops.settlement_entry", BigDecimal.class);
        BigDecimal totalMdr = jdbcTemplate.queryForObject("SELECT SUM(mdr_amount) FROM ops.settlement_entry", BigDecimal.class);
        
        BigDecimal calculatedTotal = totalNet.add(totalMdr);
        
        assertEquals(0, totalGross.compareTo(calculatedTotal),
                String.format("Equação Contábil Violada: Bruto [%s] != Líquido [%s] + MDR [%s].", totalGross, totalNet, totalMdr));
    }

    private void validateLedgerBalance() {
        BigDecimal sumOfNets = jdbcTemplate.queryForObject(
                "SELECT SUM(net_amount) FROM ops.settlement_entry WHERE status = 'SCHEDULED'", BigDecimal.class);
        
        // No LedgerEntry, o campo 'amount' representa o valor que entrou na conta
        BigDecimal ledgerSum = jdbcTemplate.queryForObject(
                "SELECT SUM(amount) FROM accounting.ledger_entry le " +
                "JOIN accounting.ledger_account la ON le.account_id = la.account_id " +
                "WHERE la.account_code = 'MERCHANT_ACCOUNT'", BigDecimal.class);

        assertEquals(0, sumOfNets.compareTo(ledgerSum),
                String.format("Erro de Integridade Financeira: Lançamentos no Ledger [%s] != Soma das Liquidações [%s].", ledgerSum, sumOfNets));
    }
}
