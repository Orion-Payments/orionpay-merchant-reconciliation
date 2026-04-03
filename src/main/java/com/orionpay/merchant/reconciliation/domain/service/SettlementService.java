package com.orionpay.merchant.reconciliation.domain.service;

import com.orionpay.merchant.reconciliation.domain.entity.SettlementEntry;
import com.orionpay.merchant.reconciliation.domain.entity.Transaction;
import com.orionpay.merchant.reconciliation.domain.enums.SettlementStatus;
import com.orionpay.merchant.reconciliation.domain.repository.SettlementRepository;
import com.orionpay.merchant.reconciliation.domain.usecase.GenerateSettlementsUseCase;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class SettlementService implements GenerateSettlementsUseCase {

    private final SettlementRepository settlementRepository;

    public SettlementService(SettlementRepository settlementRepository) {
        this.settlementRepository = settlementRepository;
    }

    @Override
    @Transactional
    public void execute(Transaction transaction) {
        int installments = getInstallmentsCount(transaction.getProductType());
        BigDecimal totalAmount = transaction.getAmount();
        BigDecimal installmentAmount = totalAmount.divide(BigDecimal.valueOf(installments), 2, RoundingMode.DOWN);
        BigDecimal remainder = totalAmount.subtract(installmentAmount.multiply(BigDecimal.valueOf(installments)));

        for (int i = 1; i <= installments; i++) {
            BigDecimal currentInstallmentAmount = installmentAmount;
            if (i == installments) {
                // Ajuste de Centavo na última parcela
                currentInstallmentAmount = currentInstallmentAmount.add(remainder);
            }

            SettlementEntry entry = new SettlementEntry();
            entry.setId(UUID.randomUUID());
            entry.setTransactionId(transaction.getId());
            entry.setMerchantId(transaction.getMerchantId());
            entry.setAmount(currentInstallmentAmount);
            
            // MDR Simulado (2.99%)
            BigDecimal mdrRate = new BigDecimal("0.0299");
            BigDecimal mdrAmount = currentInstallmentAmount.multiply(mdrRate).setScale(2, RoundingMode.HALF_UP);
            entry.setMdrAmount(mdrAmount);
            entry.setNetAmount(currentInstallmentAmount.subtract(mdrAmount));
            
            entry.setStatus(SettlementStatus.PENDING);
            entry.setInstallmentNumber(i);
            entry.setTotalInstallments(installments);
            entry.setCreatedAt(LocalDateTime.now());
            entry.setExpectedSettlementDate(LocalDateTime.now().plusDays(30L * i));
            entry.setRetryCount(0);

            settlementRepository.save(entry);
        }
    }

    private int getInstallmentsCount(String productType) {
        if ("CREDIT_PARCELADO".equals(productType)) return 3; // Simulação para o teste
        return 1;
    }
}
