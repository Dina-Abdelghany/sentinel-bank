package com.dina.banking.fraud;

import java.util.Optional;

/**
 * One fraud check. Implementations are Spring beans, so adding a rule means adding one class:
 * {@link FraudDetectionEngine} picks up every FraudRule in the context (Strategy pattern).
 */
public interface FraudRule {

    /** Stable identifier stored with alerts, e.g. HIGH_AMOUNT. */
    String code();

    Optional<FraudSignal> evaluate(FraudCheckContext context);

    default Optional<FraudSignal> signal(String reason) {
        return Optional.of(new FraudSignal(code(), reason));
    }
}
