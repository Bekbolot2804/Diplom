package com.gateway.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(nullable = false, length = 32)
    private String role;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    /** ИАФ.2: счётчик подряд идущих неудачных попыток входа */
    @Column(name = "failed_attempts", nullable = false)
    private int failedAttempts = 0;

    /** ИАФ.2: время снятия блокировки (null — не заблокирован) */
    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(name = "fraud_frozen", nullable = false)
    private boolean fraudFrozen = false;

    @Column(name = "fraud_frozen_at")
    private Instant fraudFrozenAt;

    @Column(name = "fraud_frozen_reason")
    private String fraudFrozenReason;

    @Column(name = "fraud_frozen_tx_id")
    private Long fraudFrozenTxId;

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public int getFailedAttempts() {
        return failedAttempts;
    }

    public void setFailedAttempts(int failedAttempts) {
        this.failedAttempts = failedAttempts;
    }

    public Instant getLockedUntil() {
        return lockedUntil;
    }

    public void setLockedUntil(Instant lockedUntil) {
        this.lockedUntil = lockedUntil;
    }

    public boolean isLocked() {
        return lockedUntil != null && Instant.now().isBefore(lockedUntil);
    }

    public boolean isFraudFrozen() {
        return fraudFrozen;
    }

    public void setFraudFrozen(boolean fraudFrozen) {
        this.fraudFrozen = fraudFrozen;
    }

    public Instant getFraudFrozenAt() {
        return fraudFrozenAt;
    }

    public void setFraudFrozenAt(Instant fraudFrozenAt) {
        this.fraudFrozenAt = fraudFrozenAt;
    }

    public String getFraudFrozenReason() {
        return fraudFrozenReason;
    }

    public void setFraudFrozenReason(String fraudFrozenReason) {
        this.fraudFrozenReason = fraudFrozenReason;
    }

    public Long getFraudFrozenTxId() {
        return fraudFrozenTxId;
    }

    public void setFraudFrozenTxId(Long fraudFrozenTxId) {
        this.fraudFrozenTxId = fraudFrozenTxId;
    }

    public void unfreezeFraud() {
        this.fraudFrozen = false;
        this.fraudFrozenAt = null;
        this.fraudFrozenReason = null;
        this.fraudFrozenTxId = null;
    }
}
