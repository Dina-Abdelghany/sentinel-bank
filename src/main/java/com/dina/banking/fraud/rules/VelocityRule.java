package com.dina.banking.fraud.rules;

import com.dina.banking.fraud.FraudCheckContext;
import com.dina.banking.fraud.FraudProperties;
import com.dina.banking.fraud.FraudRule;
import com.dina.banking.fraud.FraudSignal;
import com.dina.banking.model.TransactionStatus;
import com.dina.banking.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Many outgoing movements in a short window is a classic sign of a taken-over account. */
@Component
@RequiredArgsConstructor
public class VelocityRule implements FraudRule {

    private final FraudProperties properties;
    private final TransactionRepository transactionRepository;

    @Override
    public String code() {
        return "VELOCITY";
    }

    @Override
    public Optional<FraudSignal> evaluate(FraudCheckContext context) {
        long recent = transactionRepository.countOutgoingSince(context.source().getId(), TransactionStatus.COMPLETED,
                context.now().minus(properties.velocityWindow()));
        if (recent >= properties.velocityMaxTransactions()) {
            return signal(recent + " outgoing transactions in the last "
                    + properties.velocityWindow().toMinutes() + " minutes");
        }
        return Optional.empty();
    }
}
