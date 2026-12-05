package com.dina.banking.model;

public enum AlertStatus {
    OPEN,
    /** Reviewer agreed it was fraud; the source account gets frozen. */
    CONFIRMED,
    /** False positive. The blocked transaction stays blocked; the customer can retry. */
    DISMISSED
}
