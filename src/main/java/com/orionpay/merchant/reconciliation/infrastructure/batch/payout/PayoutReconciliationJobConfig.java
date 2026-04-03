package com.orionpay.merchant.reconciliation.infrastructure.batch.payout;

import com.orionpay.merchant.reconciliation.domain.entity.Payout;
import com.orionpay.merchant.reconciliation.domain.service.PaymentGatewayService;
import com.orionpay.merchant.reconciliation.domain.usecase.WithdrawMoneyUseCase;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.database.JdbcCursorItemReader;
import org.springframework.batch.item.database.builder.JdbcCursorItemReaderBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;

/**
 * Configuração do Job Zelador de Saques (PayoutReconciliationJob).
 * Focado exclusivamente em resolver o limbo de saques pendentes no banco.
 */
@Configuration
public class PayoutReconciliationJobConfig {

    @Bean
    public Job payoutReconcilerJob(JobRepository jobRepository, Step payoutReconcilerStep) {
        return new JobBuilder("payoutReconcilerJob", jobRepository)
                .start(payoutReconcilerStep)
                .build();
    }

    @Bean
    public Step payoutReconcilerStep(JobRepository jobRepository,
                                     PlatformTransactionManager transactionManager,
                                     JdbcCursorItemReader<Payout> payoutItemReader,
                                     PayoutItemProcessor payoutItemProcessor,
                                     PayoutItemWriter payoutItemWriter) {
        return new StepBuilder("payoutReconcilerStep", jobRepository)
                .<Payout, PayoutResolutionCommand>chunk(20, transactionManager)
                .reader(payoutItemReader)
                .processor(payoutItemProcessor)
                .writer(payoutItemWriter)
                .faultTolerant()
                .skip(Exception.class) 
                .skipLimit(100)
                .build();
    }

    @Bean
    public JdbcCursorItemReader<Payout> payoutItemReader(DataSource dataSource) {
        return new JdbcCursorItemReaderBuilder<Payout>()
                .name("payoutItemReader")
                .dataSource(dataSource)
                .sql("SELECT * FROM accounting.payout WHERE status = 'WAITING_BANK_CONFIRMATION' AND updated_at < (NOW() - INTERVAL '5 minutes')")
                .rowMapper(new BeanPropertyRowMapper<>(Payout.class))
                .build();
    }

    @Bean
    public PayoutItemProcessor payoutItemProcessor(PaymentGatewayService paymentGatewayService) {
        return new PayoutItemProcessor(paymentGatewayService);
    }

    @Bean
    public PayoutItemWriter payoutItemWriter(WithdrawMoneyUseCase withdrawMoneyUseCase) {
        return new PayoutItemWriter(withdrawMoneyUseCase);
    }
}
