package com.dina.banking.dto.response;

import com.dina.banking.model.AlertStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record FraudAlertResponse(
        Long id,
        String transactionReference,
        String transactionType,
        String sourceAccount,
        String targetAccount,
        BigDecimal amount,
        List<String> rules,
        String reasons,
        AlertStatus status,
        String reviewedBy,
        String reviewNote,
        Instant createdAt,
        Instant reviewedAt) {
}
