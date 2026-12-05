package com.dina.banking.fraud;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.time.Duration;

/**
 * Fraud thresholds, configurable per environment in application.yml (banking.fraud.*).
 *
 * @param highAmountThreshold   a single outgoing movement above this is suspicious
 * @param velocityMaxTransactions completed outgoing movements allowed inside {@code velocityWindow}
 * @param velocityWindow        sliding window for the velocity rule
 * @param dailyOutgoingLimit    max total outgoing amount in any rolling 24 hours
 * @param newAccountAge         accounts younger than this are "new"
 * @param newAccountMaxAmount   largest single outgoing amount allowed from a new account
 */
@ConfigurationProperties(prefix = "banking.fraud")
public record FraudProperties(
        BigDecimal highAmountThreshold,
        int velocityMaxTransactions,
        Duration velocityWindow,
        BigDecimal dailyOutgoingLimit,
        Duration newAccountAge,
        BigDecimal newAccountMaxAmount) {
}
