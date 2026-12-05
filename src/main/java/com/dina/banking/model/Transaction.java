package com.dina.banking.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * One money movement. Deposits have no source account, withdrawals have no target account.
 * Blocked (fraud-suspected) attempts are stored too, as evidence for the review.
 */
@Entity
@Table(name = "transactions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Public identifier returned to clients; internal ids are never exposed. */
    @Column(nullable = false, unique = true, updatable = false)
    private String reference;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private TransactionType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private TransactionStatus status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_account_id", updatable = false)
    private Account sourceAccount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_account_id", updatable = false)
    private Account targetAccount;

    @Column(nullable = false, precision = 19, scale = 2, updatable = false)
    private BigDecimal amount;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "initiated_by", nullable = false, updatable = false)
    private User initiatedBy;

    @Column(updatable = false)
    private String idempotencyKey;

    @Column(updatable = false)
    private String failureReason;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Transaction(TransactionType type, TransactionStatus status, Account source, Account target,
                        BigDecimal amount, User initiatedBy, String idempotencyKey, String failureReason,
                        Instant createdAt) {
        this.reference = UUID.randomUUID().toString();
        this.type = type;
        this.status = status;
        this.sourceAccount = source;
        this.targetAccount = target;
        this.amount = amount;
        this.initiatedBy = initiatedBy;
        this.idempotencyKey = idempotencyKey;
        this.failureReason = failureReason;
        this.createdAt = createdAt;
    }

    public static Transaction completed(TransactionType type, Account source, Account target, BigDecimal amount,
                                        User initiatedBy, String idempotencyKey, Instant now) {
        return new Transaction(type, TransactionStatus.COMPLETED, source, target, amount, initiatedBy,
                idempotencyKey, null, now);
    }

    public static Transaction blocked(TransactionType type, Account source, Account target, BigDecimal amount,
                                      User initiatedBy, String idempotencyKey, String reason, Instant now) {
        return new Transaction(type, TransactionStatus.BLOCKED, source, target, amount, initiatedBy,
                idempotencyKey, reason, now);
    }

    /** True when a retried request carries the same payload as the original one. */
    public boolean matches(TransactionType type, String sourceNumber, String targetNumber, BigDecimal amount) {
        return this.type == type
                && Objects.equals(accountNumber(sourceAccount), sourceNumber)
                && Objects.equals(accountNumber(targetAccount), targetNumber)
                && this.amount.compareTo(amount) == 0;
    }

    private static String accountNumber(Account account) {
        return account == null ? null : account.getAccountNumber();
    }
}
