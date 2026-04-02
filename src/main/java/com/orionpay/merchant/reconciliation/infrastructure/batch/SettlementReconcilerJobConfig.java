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
import org.springframework.batch.item.database.JpaPagingItemReader;
import org.springframework.batch.item.database.builder.JpaPagingItemReaderBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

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
                                         JpaPagingItemReader<SettlementEntry> settlementItemReader,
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
    public JpaPagingItemReader<SettlementEntry> settlementItemReader(EntityManagerFactory entityManagerFactory) {
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("status", SettlementStatus.PENDING);
        
        // JpaPagingItemReader usa JPQL, o que garante o mapeamento correto da entidade
        return new JpaPagingItemReaderBuilder<SettlementEntry>()
                .name("settlementItemReader")
                .entityManagerFactory(entityManagerFactory)
                .queryString("SELECT s FROM SettlementEntry s WHERE s.status = :status AND (s.retryCount IS NULL OR s.retryCount < 3) ORDER BY s.createdAt ASC")
                .parameterValues(parameters)
                .pageSize(100)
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
