package com.dina.banking.model;

import com.dina.banking.exception.BusinessRuleException;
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

/**
 * A bank account. Balance changes only go through {@link #debit} and {@link #credit},
 * so the "no negative balance" and "only active accounts move money" rules live in one place
 * (and are backed by a CHECK constraint in the database).
 */
@Entity
@Table(name = "accounts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Account {

    public static final String DEFAULT_CURRENCY = "EGP";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, updatable = false)
    private String accountNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false, updatable = false)
    private User owner;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal balance;

    @Column(nullable = false, updatable = false)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AccountStatus status;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    public Account(String accountNumber, User owner, Instant createdAt) {
        this.accountNumber = accountNumber;
        this.owner = owner;
        this.balance = BigDecimal.ZERO.setScale(2);
        this.currency = DEFAULT_CURRENCY;
        this.status = AccountStatus.ACTIVE;
        this.createdAt = createdAt;
    }

    /** Compares ids, not objects: the owner may be a lazy Hibernate proxy. */
    public boolean isOwnedBy(User user) {
        return owner.getId().equals(user.getId());
    }

    public boolean isActive() {
        return status == AccountStatus.ACTIVE;
    }

    /** Throws 422 ACCOUNT_NOT_ACTIVE when the account is frozen. */
    public void ensureActive() {
        if (!isActive()) {
            throw new BusinessRuleException("ACCOUNT_NOT_ACTIVE", "Account " + accountNumber + " is " + status);
        }
    }

    public boolean canCover(BigDecimal amount) {
        return balance.compareTo(amount) >= 0;
    }

    /** Takes money out. Refuses to overdraw or to touch a frozen account. */
    public void debit(BigDecimal amount) {
        ensureActive();
        if (!canCover(amount)) {
            throw new BusinessRuleException("INSUFFICIENT_FUNDS", "Insufficient funds in account " + accountNumber);
        }
        balance = balance.subtract(amount);
    }

    /** Puts money in. Refuses a frozen account. */
    public void credit(BigDecimal amount) {
        ensureActive();
        balance = balance.add(amount);
    }

    /** Blocks all money movement in and out (admin action, or a confirmed fraud alert). */
    public void freeze() {
        if (status == AccountStatus.FROZEN) {
            throw new BusinessRuleException("ACCOUNT_ALREADY_FROZEN", "Account " + accountNumber + " is already frozen");
        }
        status = AccountStatus.FROZEN;
    }

    public void unfreeze() {
        if (status != AccountStatus.FROZEN) {
            throw new BusinessRuleException("ACCOUNT_NOT_FROZEN", "Account " + accountNumber + " is not frozen");
        }
        status = AccountStatus.ACTIVE;
    }
}
