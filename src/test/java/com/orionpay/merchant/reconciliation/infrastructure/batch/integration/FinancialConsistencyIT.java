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
import org.springframework.context.ApplicationContext;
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
        // Este teste é do job, não da fila: sem isso o @RabbitListener tenta o RabbitMQ real da máquina e o contexto não sobe.
        registry.add("spring.rabbitmq.listener.simple.auto-startup", () -> "false");
        registry.add("spring.rabbitmq.listener.direct.auto-startup", () -> "false");
    }

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ApplicationContext context;

    @Test
    void onlyJobIsSettlementReconciler_stuckWithdrawalsBelongToPayout() {
        // Saques presos (WAITING_BANK_CONFIRMATION) são do orionpay-merchant-payout (ADR 0002 do merchant-service).
        // O antigo payoutReconciliationJob ("Zelador") lançava WITHDRAWAL_COMPLETED (débito de novo) ao confirmar
        // e marcava FAILED sem devolver o dinheiro.
        org.assertj.core.api.Assertions.assertThat(context.getBeanNamesForType(Job.class))
                .containsExactly("settlementReconcilerJob");
    }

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
        jdbcTemplate.execute("TRUNCATE TABLE core.merchant CASCADE");

        // ledger_account.merchant_id tem FK para core.merchant: os dois titulares precisam existir.
        UUID houseId = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO core.merchant (id, document, legal_name, status) VALUES (?, '11111111000111', 'Lojista', 'ACTIVE')", merchantId);
        jdbcTemplate.update("INSERT INTO core.merchant (id, document, legal_name, status) VALUES (?, '22222222000122', 'OrionPay', 'ACTIVE')", houseId);

        // Criar conta contábil do lojista
        jdbcTemplate.update("INSERT INTO accounting.ledger_account (id, account_id, merchant_id, account_code, balance, active, version) " +
                "VALUES (?, ?, ?, 'MERCHANT_ACCOUNT', 0.0, true, 0)", UUID.randomUUID(), UUID.randomUUID(), merchantId);

        // Criar conta de receita da OrionPay
        jdbcTemplate.update("INSERT INTO accounting.ledger_account (id, account_id, merchant_id, account_code, balance, active, version) " +
                "VALUES (?, ?, ?, 'REVENUE_MDR', 0.0, true, 0)", UUID.randomUUID(), UUID.randomUUID(), houseId);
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
        ageSettlementsBeyondReaderDelay();
        JobParameters params = new JobParametersBuilder()
                .addLong("time", System.currentTimeMillis())
                .toJobParameters();
        jobLauncher.run(settlementReconcilerJob, params);

        // --- VALIDAÇÕES DE AUDITORIA ---

        // A. Consistência de Parcelas (Soma do Bruto == Transação Original)
        validateSumOfInstallments("10.00", t1.getId());

        // B. Consistência Total (Líquido + Taxas == Bruto)
        validateAccountingEquation();

        // C. Reconciliar só agenda a parcela: nada entra no saldo antes do vencimento (ADR 0001).
        //    Quem credita o ledger é o orionpay.merchant.settlement, parcela por parcela.
        validateAllScheduledAndNoLedgerCredit();
    }

    @Test
    void shouldReconcileMerchantWithoutLedgerAccount() throws Exception {
        // Antes: "Conta contábil do lojista não encontrada" travava o job a cada minuto (o chunk inteiro voltava).
        // Sem crédito no ledger, a reconciliação não depende de conta contábil.
        jdbcTemplate.execute("TRUNCATE TABLE accounting.ledger_account CASCADE");
        createTransaction(new BigDecimal("42.00"), "DEBIT");
        ageSettlementsBeyondReaderDelay();

        jobLauncher.run(settlementReconcilerJob, new JobParametersBuilder()
                .addLong("time", System.currentTimeMillis())
                .toJobParameters());

        validateAllScheduledAndNoLedgerCredit();
    }

    /** O leitor do job só pega parcelas PENDING criadas há mais de 10 min (ver settlementItemReader). */
    private void ageSettlementsBeyondReaderDelay() {
        jdbcTemplate.update("UPDATE ops.settlement_entry SET created_at = now() - interval '1 hour'");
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

    private void validateAllScheduledAndNoLedgerCredit() {
        Integer notScheduled = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM ops.settlement_entry WHERE status <> 'SCHEDULED'", Integer.class);
        assertEquals(0, notScheduled, "Toda parcela reconciliada deve ficar SCHEDULED.");

        Integer ledgerEntries = jdbcTemplate.queryForObject("SELECT count(*) FROM accounting.ledger_entry", Integer.class);
        assertEquals(0, ledgerEntries,
                "Reconciliação não pode lançar no ledger: o saldo é só dinheiro liberado (crédito no vencimento, pelo settlement).");

        BigDecimal balance = jdbcTemplate.queryForObject(
                "SELECT coalesce(sum(balance), 0) FROM accounting.ledger_account", BigDecimal.class);
        assertEquals(0, BigDecimal.ZERO.compareTo(balance), "Saldo das contas não pode mudar na reconciliação.");
    }
}
