package com.dina.banking.fraud;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * Runs every rule and returns all signals, not just the first one: a reviewer
 * deciding on an alert should see every reason the transaction looked suspicious.
 */
@Service
@RequiredArgsConstructor
public class FraudDetectionEngine {

    private final List<FraudRule> rules;

    public List<FraudSignal> evaluate(FraudCheckContext context) {
        return rules.stream()
                .map(rule -> rule.evaluate(context))
                .flatMap(Optional::stream)
                .toList();
    }
}
