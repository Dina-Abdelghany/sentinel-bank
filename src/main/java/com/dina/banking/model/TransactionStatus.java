package com.dina.banking.model;

public enum TransactionStatus {
    COMPLETED,
    /** Stopped by the fraud engine before any balance changed. */
    BLOCKED
}
