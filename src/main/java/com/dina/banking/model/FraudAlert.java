package com.dina.banking.model;

import com.dina.banking.exception.ConflictException;
import com.dina.banking.fraud.FraudSignal;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * An alert opened for every blocked transaction, waiting for an admin decision.
 * <p>
 * Stores every rule that fired (not only the first) so the reviewer sees the full picture.
 * An alert can be reviewed once; a second review is a 409 conflict.
 */
@Entity
@Table(name = "fraud_alerts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FraudAlert {

    private static final String SEPARATOR = ",";
    private static final String REASON_SEPARATOR = " | ";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transaction_id", nullable = false, unique = true, updatable = false)
    private Transaction transaction;

    @Column(nullable = false, updatable = false)
    private String ruleCodes;

    @Column(nullable = false, updatable = false)
    private String reasons;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AlertStatus status;

    private String reviewedBy;

    private String reviewNote;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant reviewedAt;

    public FraudAlert(Transaction transaction, List<FraudSignal> signals, Instant createdAt) {
        this.transaction = transaction;
        this.ruleCodes = signals.stream().map(FraudSignal::ruleCode).collect(Collectors.joining(SEPARATOR));
        this.reasons = signals.stream().map(FraudSignal::reason).collect(Collectors.joining(REASON_SEPARATOR));
        this.status = AlertStatus.OPEN;
        this.createdAt = createdAt;
    }

    public List<String> ruleCodeList() {
        return Arrays.asList(ruleCodes.split(SEPARATOR));
    }

    public void review(ReviewDecision decision, String reviewer, String note, Instant now) {
        if (status != AlertStatus.OPEN) {
            throw new ConflictException("ALERT_ALREADY_REVIEWED", "Fraud alert " + id + " was already reviewed");
        }
        this.status = decision == ReviewDecision.CONFIRM ? AlertStatus.CONFIRMED : AlertStatus.DISMISSED;
        this.reviewedBy = reviewer;
        this.reviewNote = note;
        this.reviewedAt = now;
    }
}
