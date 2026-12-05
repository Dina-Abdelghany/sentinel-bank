package com.dina.banking.exception;

import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Map;

/**
 * Raised after a suspicious transaction has been recorded as BLOCKED.
 * Services that throw it are annotated with {@code noRollbackFor} so the blocked
 * transaction, the fraud alert and the audit entry survive while balances stay untouched.
 */
public class FraudDetectedException extends ApiException {

    private final String transactionReference;
    private final List<String> rules;

    public FraudDetectedException(String transactionReference, List<String> rules) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "FRAUD_SUSPECTED",
                "The transaction was blocked by fraud checks and sent for review");
        this.transactionReference = transactionReference;
        this.rules = List.copyOf(rules);
    }

    public String getTransactionReference() {
        return transactionReference;
    }

    public List<String> getRules() {
        return rules;
    }

    @Override
    public Map<String, Object> getProperties() {
        return Map.of("transactionReference", transactionReference, "rules", rules);
    }
}
