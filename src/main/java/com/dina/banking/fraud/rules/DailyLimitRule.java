package com.dina.banking.fraud.rules;

import com.dina.banking.fraud.FraudCheckContext;
import com.dina.banking.fraud.FraudProperties;
import com.dina.banking.fraud.FraudRule;
import com.dina.banking.fraud.FraudSignal;
import com.dina.banking.model.TransactionStatus;
import com.dina.banking.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Optional;

/**
 * Catches "salami" draining: many amounts that each stay under the high-amount rule but add up.
 * Uses a rolling 24 hours so the limit can't be doubled by splitting around midnight.
 */
@Component
@RequiredArgsConstructor
public class DailyLimitRule implements FraudRule {

    private static final Duration WINDOW = Duration.ofHours(24);

    private final FraudProperties properties;
    private final TransactionRepository transactionRepository;

    @Override
    public String code() {
        return "DAILY_LIMIT";
    }

    @Override
    public Optional<FraudSignal> evaluate(FraudCheckContext context) {
        BigDecimal sent = transactionRepository.sumOutgoingSince(context.source().getId(),
                TransactionStatus.COMPLETED, context.now().minus(WINDOW));
        BigDecimal total = (sent == null ? BigDecimal.ZERO : sent).add(context.amount());
        if (total.compareTo(properties.dailyOutgoingLimit()) > 0) {
            return signal("Outgoing total of " + total + " in 24 hours would exceed the limit of "
                    + properties.dailyOutgoingLimit());
        }
        return Optional.empty();
    }
}
