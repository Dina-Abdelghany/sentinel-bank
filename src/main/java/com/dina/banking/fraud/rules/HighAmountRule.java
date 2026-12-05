package com.dina.banking.fraud.rules;

import com.dina.banking.fraud.FraudCheckContext;
import com.dina.banking.fraud.FraudProperties;
import com.dina.banking.fraud.FraudRule;
import com.dina.banking.fraud.FraudSignal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class HighAmountRule implements FraudRule {

    private final FraudProperties properties;

    @Override
    public String code() {
        return "HIGH_AMOUNT";
    }

    @Override
    public Optional<FraudSignal> evaluate(FraudCheckContext context) {
        if (context.amount().compareTo(properties.highAmountThreshold()) > 0) {
            return signal("Amount " + context.amount() + " exceeds the single-transaction limit of "
                    + properties.highAmountThreshold());
        }
        return Optional.empty();
    }
}
