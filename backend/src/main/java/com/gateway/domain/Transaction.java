package com.gateway.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "transactions")
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;

    private String merchant;

    @Column(name = "features_json")
    private String featuresJson;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(name = "bank_status", length = 32)
    private String bankStatus;

    @Column(name = "ml_fraud_score")
    private Double mlFraudScore;

    @Column(name = "ml_is_fraud")
    private Boolean mlIsFraud;

    @Column(name = "spark_fraud_score")
    private Double sparkFraudScore;

    @Column(name = "spark_is_fraud")
    private Boolean sparkIsFraud;

    @Column(name = "spark_processed", nullable = false)
    private boolean sparkProcessed;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Long getId() {
        return id;
    }

    public Long getAccountId() {
        return accountId;
    }

    public void setAccountId(Long accountId) {
        this.accountId = accountId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getMerchant() {
        return merchant;
    }

    public void setMerchant(String merchant) {
        this.merchant = merchant;
    }

    public String getFeaturesJson() {
        return featuresJson;
    }

    public void setFeaturesJson(String featuresJson) {
        this.featuresJson = featuresJson;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getBankStatus() {
        return bankStatus;
    }

    public void setBankStatus(String bankStatus) {
        this.bankStatus = bankStatus;
    }

    public Double getMlFraudScore() {
        return mlFraudScore;
    }

    public void setMlFraudScore(Double mlFraudScore) {
        this.mlFraudScore = mlFraudScore;
    }

    public Boolean getMlIsFraud() {
        return mlIsFraud;
    }

    public void setMlIsFraud(Boolean mlIsFraud) {
        this.mlIsFraud = mlIsFraud;
    }

    public Double getSparkFraudScore() {
        return sparkFraudScore;
    }

    public void setSparkFraudScore(Double sparkFraudScore) {
        this.sparkFraudScore = sparkFraudScore;
    }

    public Boolean getSparkIsFraud() {
        return sparkIsFraud;
    }

    public void setSparkIsFraud(Boolean sparkIsFraud) {
        this.sparkIsFraud = sparkIsFraud;
    }

    public boolean isSparkProcessed() {
        return sparkProcessed;
    }

    public void setSparkProcessed(boolean sparkProcessed) {
        this.sparkProcessed = sparkProcessed;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
