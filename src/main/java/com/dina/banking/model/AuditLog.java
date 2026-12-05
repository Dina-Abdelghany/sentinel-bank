package com.dina.banking.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

import java.time.Instant;

/** Append-only record of who did what. Hibernate never issues UPDATEs for it. */
@Entity
@Immutable
@Table(name = "audit_logs")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private AuditAction action;

    /** Username of whoever triggered the action. */
    @Column(updatable = false)
    private String actor;

    /** What the action was about: a username, account number or transaction reference. */
    @Column(updatable = false)
    private String targetRef;

    @Column(updatable = false)
    private String details;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    public AuditLog(AuditAction action, String actor, String targetRef, String details, Instant createdAt) {
        this.action = action;
        // Values can come straight from a request (e.g. a username that doesn't exist), so cap them.
        this.actor = cap(actor, 30);
        this.targetRef = cap(targetRef, 100);
        this.details = cap(details, 1000);
        this.createdAt = createdAt;
    }

    private static String cap(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
