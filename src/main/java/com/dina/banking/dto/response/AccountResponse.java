package com.dina.banking.dto.response;

import com.dina.banking.model.AccountStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record AccountResponse(String accountNumber, String ownerUsername, BigDecimal balance, String currency,
                              AccountStatus status, Instant createdAt) {
}
