package com.orionpay.merchant.reconciliation.domain.entity;

import com.orionpay.merchant.reconciliation.domain.enums.SettlementStatus;
import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Entity
@Table(name = "settlement_entry", schema = "ops")
public class SettlementEntry {
    @Id
    private UUID id;
    private UUID transactionId;
    private UUID merchantId;
    private String terminalId;
    private BigDecimal mdrAmount;
    private BigDecimal netAmount;
    private LocalDateTime expectedSettlementDate;
    private LocalDateTime paidAt;
    
    @Enumerated(EnumType.STRING)
    private SettlementStatus status; // e.g., PENDING, SCHEDULED, FAILED
    
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private BigDecimal amount;
    private BigDecimal mdrRate;
    private LocalDateTime processedAt;
    private BigDecimal mdrPercentage;
    private BigDecimal originalAmount;
    private Boolean isAnticipated;
    private Boolean isBlocked;
    private Integer installmentNumber;
    private Integer totalInstallments;
    private Integer retryCount = 0; // Added for retry logic


}
