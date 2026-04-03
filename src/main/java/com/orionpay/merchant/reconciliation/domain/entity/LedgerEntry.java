package com.orionpay.merchant.reconciliation.domain.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "ledger_entry", schema = "accounting")
public class LedgerEntry {

    @Id
    private UUID id;

    private BigDecimal amount;

    @Column(name = "correlation_id")
    private UUID correlationId;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    private String description;

    private String type; // CREDIT, DEBIT, WITHDRAWAL_HOLD, WITHDRAWAL_COMPLETED, etc.

    private Long version;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "journal_id", nullable = false, foreignKey = @ForeignKey(name = "fkc0ur4kcuw3drackpqr7haq7iy"))
    private Journal journal;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", foreignKey = @ForeignKey(name = "fk832rslhhimdytciwj5fmmbnhh"))
    private LedgerAccount account;

    @Column(name = "available_at", nullable = false)
    private LocalDateTime availableAt;

    public LedgerEntry() {}

    // Getters and Setters
    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public UUID getCorrelationId() { return correlationId; }
    public void setCorrelationId(UUID correlationId) { this.correlationId = correlationId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
    public Journal getJournal() { return journal; }
    public void setJournal(Journal journal) { this.journal = journal; }
    public LedgerAccount getAccount() { return account; }
    public void setAccount(LedgerAccount account) { this.account = account; }
    public LocalDateTime getAvailableAt() { return availableAt; }
    public void setAvailableAt(LocalDateTime availableAt) { this.availableAt = availableAt; }
}
