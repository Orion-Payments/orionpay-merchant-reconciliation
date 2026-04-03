package com.orionpay.merchant.reconciliation.infrastructure.batch;

import com.orionpay.merchant.reconciliation.domain.entity.SettlementEntry;
import com.orionpay.merchant.reconciliation.domain.enums.SettlementStatus;
import com.orionpay.merchant.reconciliation.domain.repository.SettlementRepository;
import com.orionpay.merchant.reconciliation.domain.usecase.ReconcileSettlementUseCase;
import jakarta.persistence.EntityManagerFactory;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.database.JpaCursorItemReader;
import org.springframework.batch.item.database.builder.JpaCursorItemReaderBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Configuration
public class SettlementReconcilerJobConfig {

    @Bean
    public Job settlementReconcilerJob(JobRepository jobRepository, Step settlementReconcilerStep) {
        return new JobBuilder("settlementReconcilerJob", jobRepository)
                .start(settlementReconcilerStep)
                .build();
    }

    @Bean
    public Step settlementReconcilerStep(JobRepository jobRepository,
                                         PlatformTransactionManager transactionManager,
                                         JpaCursorItemReader<SettlementEntry> settlementItemReader,
                                         SettlementItemProcessor settlementItemProcessor,
                                         SettlementItemWriter settlementItemWriter,
                                         SettlementSkipPolicy settlementSkipPolicy) {
        return new StepBuilder("settlementReconcilerStep", jobRepository)
                .<SettlementEntry, SettlementEntry>chunk(10, transactionManager)
                .reader(settlementItemReader)
                .processor(settlementItemProcessor)
                .writer(settlementItemWriter)
                .faultTolerant()
                .skipPolicy(settlementSkipPolicy)
                .build();
    }

    @Bean
    public JpaCursorItemReader<SettlementEntry> settlementItemReader(EntityManagerFactory entityManagerFactory) {
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("status", SettlementStatus.PENDING);
        parameters.put("delayTime", LocalDateTime.now().minusMinutes(10));
        
        return new JpaCursorItemReaderBuilder<SettlementEntry>()
                .name("settlementItemReader")
                .entityManagerFactory(entityManagerFactory)
                .queryString("SELECT s FROM SettlementEntry s WHERE s.status = :status AND s.createdAt < :delayTime AND (s.retryCount IS NULL OR s.retryCount < 3) ORDER BY s.createdAt ASC")
                .parameterValues(parameters)
                .saveState(false) // CRÍTICO: Para Reconciliação, o estado é controlado pelo banco (status=PENDING), não pelo Batch.
                .build();
    }

    @Bean
    public SettlementItemProcessor settlementItemProcessor(ReconcileSettlementUseCase reconcileSettlementUseCase) {
        return new SettlementItemProcessor(reconcileSettlementUseCase);
    }

    @Bean
    public SettlementItemWriter settlementItemWriter(SettlementRepository settlementRepository) {
        return new SettlementItemWriter(settlementRepository);
    }

    @Bean
    public SettlementSkipPolicy settlementSkipPolicy() {
        return new SettlementSkipPolicy();
    }
}
