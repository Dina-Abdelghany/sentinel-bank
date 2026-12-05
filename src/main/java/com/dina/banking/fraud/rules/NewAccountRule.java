package com.dina.banking.fraud.rules;

import com.dina.banking.fraud.FraudCheckContext;
import com.dina.banking.fraud.FraudProperties;
import com.dina.banking.fraud.FraudRule;
import com.dina.banking.fraud.FraudSignal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Accounts opened only to pass stolen money through are emptied right after they are funded. */
@Component
@RequiredArgsConstructor
public class NewAccountRule implements FraudRule {

    private final FraudProperties properties;

    @Override
    public String code() {
        return "NEW_ACCOUNT";
    }

    @Override
    public Optional<FraudSignal> evaluate(FraudCheckContext context) {
        boolean isNew = context.source().getCreatedAt().isAfter(context.now().minus(properties.newAccountAge()));
        if (isNew && context.amount().compareTo(properties.newAccountMaxAmount()) > 0) {
            return signal("Account is younger than " + properties.newAccountAge().toHours()
                    + " hours and the amount exceeds " + properties.newAccountMaxAmount());
        }
        return Optional.empty();
    }
}
