package com.dina.banking.dto.response;

public record TransactionResult(TransactionResponse transaction, boolean replayed) {
}
