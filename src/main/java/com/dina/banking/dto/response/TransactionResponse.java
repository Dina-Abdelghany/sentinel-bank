package com.dina.banking.dto.response;

import com.dina.banking.model.TransactionStatus;
import com.dina.banking.model.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;

public record TransactionResponse(
        String reference,
        TransactionType type,
        TransactionStatus status,
        String sourceAccount,
        String targetAccount,
        BigDecimal amount,
        String failureReason,
        Instant createdAt) {
}
