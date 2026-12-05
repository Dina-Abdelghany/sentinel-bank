package com.dina.banking.model;

public enum AccountStatus {
    ACTIVE,
    /** Blocked by an admin, usually after a confirmed fraud alert. No money can move in or out. */
    FROZEN
}
