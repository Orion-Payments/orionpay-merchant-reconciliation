package com.orionpay.merchant.reconciliation.domain.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "transaction", schema = "core")
public class Transaction {
    @Id
    private UUID id;
    private BigDecimal amount;
    private String authCode;
    private String cardBin;
    private String cardBrand;
    private String cardHolderName;
    private String cardLastFour;
    private LocalDateTime createdAt;
    private String currency;
    private BigDecimal netAmount;
    private String nsu;
    private String productType;
    private String sourceEntryMode;
    private String sourceIpAddress;
    private String sourceSoftwareVersion;
    private String sourceTerminalSn;
    private String status;
    private UUID merchantId;
    private String authorizationCode;
    private String externalReference;
    private UUID terminalId;
    private String ipAddress;
    private String terminalSerialNumber;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getAuthCode() { return authCode; }
    public void setAuthCode(String authCode) { this.authCode = authCode; }
    public String getCardBin() { return cardBin; }
    public void setCardBin(String cardBin) { this.cardBin = cardBin; }
    public String getCardBrand() { return cardBrand; }
    public void setCardBrand(String cardBrand) { this.cardBrand = cardBrand; }
    public String getCardHolderName() { return cardHolderName; }
    public void setCardHolderName(String cardHolderName) { this.cardHolderName = cardHolderName; }
    public String getCardLastFour() { return cardLastFour; }
    public void setCardLastFour(String cardLastFour) { this.cardLastFour = cardLastFour; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public BigDecimal getNetAmount() { return netAmount; }
    public void setNetAmount(BigDecimal netAmount) { this.netAmount = netAmount; }
    public String getNsu() { return nsu; }
    public void setNsu(String nsu) { this.nsu = nsu; }
    public String getProductType() { return productType; }
    public void setProductType(String productType) { this.productType = productType; }
    public String getSourceEntryMode() { return sourceEntryMode; }
    public void setSourceEntryMode(String sourceEntryMode) { this.sourceEntryMode = sourceEntryMode; }
    public String getSourceIpAddress() { return sourceIpAddress; }
    public void setSourceIpAddress(String sourceIpAddress) { this.sourceIpAddress = sourceIpAddress; }
    public String getSourceSoftwareVersion() { return sourceSoftwareVersion; }
    public void setSourceSoftwareVersion(String sourceSoftwareVersion) { this.sourceSoftwareVersion = sourceSoftwareVersion; }
    public String getSourceTerminalSn() { return sourceTerminalSn; }
    public void setSourceTerminalSn(String sourceTerminalSn) { this.sourceTerminalSn = sourceTerminalSn; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public UUID getMerchantId() { return merchantId; }
    public void setMerchantId(UUID merchantId) { this.merchantId = merchantId; }
    public String getAuthorizationCode() { return authorizationCode; }
    public void setAuthorizationCode(String authorizationCode) { this.authorizationCode = authorizationCode; }
    public String getExternalReference() { return externalReference; }
    public void setExternalReference(String externalReference) { this.externalReference = externalReference; }
    public UUID getTerminalId() { return terminalId; }
    public void setTerminalId(UUID terminalId) { this.terminalId = terminalId; }
    public String getIpAddress() { return ipAddress; }
    public void setIpAddress(String ipAddress) { this.ipAddress = ipAddress; }
    public String getTerminalSerialNumber() { return terminalSerialNumber; }
    public void setTerminalSerialNumber(String terminalSerialNumber) { this.terminalSerialNumber = terminalSerialNumber; }
}
