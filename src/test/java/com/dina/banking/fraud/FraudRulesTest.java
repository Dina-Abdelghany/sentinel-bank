package com.dina.banking.fraud;

import com.dina.banking.fraud.rules.DailyLimitRule;
import com.dina.banking.fraud.rules.HighAmountRule;
import com.dina.banking.fraud.rules.NewAccountRule;
import com.dina.banking.fraud.rules.VelocityRule;
import com.dina.banking.model.Account;
import com.dina.banking.model.TransactionStatus;
import com.dina.banking.model.TransactionType;
import com.dina.banking.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for each fraud rule's boundaries. Uses a fixed instant and a mocked
 * repository, so no Spring context or database is needed.
 */
class FraudRulesTest {

    private static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");
    private static final FraudProperties PROPERTIES = new FraudProperties(
            new BigDecimal("10000.00"), 3, Duration.ofMinutes(10),
            new BigDecimal("20000.00"), Duration.ofHours(24), new BigDecimal("2000.00"));

    private TransactionRepository transactions;
    private Account oldAccount;

    @BeforeEach
    void setUp() {
        transactions = mock(TransactionRepository.class);
        oldAccount = account(1L, NOW.minus(Duration.ofDays(30)));
    }

    @Nested
    class HighAmount {

        private final HighAmountRule rule = new HighAmountRule(PROPERTIES);

        @Test
        void allowsAmountEqualToTheThreshold() {
            assertThat(rule.evaluate(context(oldAccount, "10000.00"))).isEmpty();
        }

        @Test
        void flagsAmountAboveTheThreshold() {
            assertThat(rule.evaluate(context(oldAccount, "10000.01")))
                    .map(FraudSignal::ruleCode).contains("HIGH_AMOUNT");
        }
    }

    @Nested
    class Velocity {

        private VelocityRule rule;

        @BeforeEach
        void setUp() {
            rule = new VelocityRule(PROPERTIES, transactions);
        }

        @Test
        void allowsActivityBelowTheLimit() {
            when(transactions.countOutgoingSince(eq(1L), eq(TransactionStatus.COMPLETED), any())).thenReturn(2L);
            assertThat(rule.evaluate(context(oldAccount, "50.00"))).isEmpty();
        }

        @Test
        void flagsWhenTheLimitIsReachedInsideTheConfiguredWindow() {
            // Exact arguments: proves the rule asks for "completed, since now minus 10 minutes".
            when(transactions.countOutgoingSince(1L, TransactionStatus.COMPLETED, NOW.minus(Duration.ofMinutes(10))))
                    .thenReturn(3L);
            assertThat(rule.evaluate(context(oldAccount, "50.00")))
                    .map(FraudSignal::ruleCode).contains("VELOCITY");
        }
    }

    @Nested
    class DailyLimit {

        private DailyLimitRule rule;

        @BeforeEach
        void setUp() {
            rule = new DailyLimitRule(PROPERTIES, transactions);
        }

        @Test
        void treatsNoPreviousTransactionsAsZero() {
            when(transactions.sumOutgoingSince(eq(1L), eq(TransactionStatus.COMPLETED), any())).thenReturn(null);
            assertThat(rule.evaluate(context(oldAccount, "9000.00"))).isEmpty();
        }

        @Test
        void allowsReachingTheLimitExactly() {
            when(transactions.sumOutgoingSince(eq(1L), eq(TransactionStatus.COMPLETED), eq(NOW.minus(Duration.ofHours(24)))))
                    .thenReturn(new BigDecimal("15000.00"));
            assertThat(rule.evaluate(context(oldAccount, "5000.00"))).isEmpty();
        }

        @Test
        void flagsWhenTheRollingTotalWouldExceedTheLimit() {
            when(transactions.sumOutgoingSince(eq(1L), eq(TransactionStatus.COMPLETED), any()))
                    .thenReturn(new BigDecimal("15000.00"));
            assertThat(rule.evaluate(context(oldAccount, "5000.01")))
                    .map(FraudSignal::ruleCode).contains("DAILY_LIMIT");
        }
    }

    @Nested
    class NewAccount {

        private final NewAccountRule rule = new NewAccountRule(PROPERTIES);

        @Test
        void flagsLargeAmountFromAccountOpenedToday() {
            Account fresh = account(2L, NOW.minus(Duration.ofHours(2)));
            assertThat(rule.evaluate(context(fresh, "2500.00")))
                    .map(FraudSignal::ruleCode).contains("NEW_ACCOUNT");
        }

        @Test
        void allowsSmallAmountFromNewAccount() {
            Account fresh = account(2L, NOW.minus(Duration.ofHours(2)));
            assertThat(rule.evaluate(context(fresh, "2000.00"))).isEmpty();
        }

        @Test
        void allowsLargeAmountFromEstablishedAccount() {
            assertThat(rule.evaluate(context(oldAccount, "9000.00"))).isEmpty();
        }
    }

    @Test
    void engineReportsEverySignalNotJustTheFirst() {
        FraudRule alwaysA = new StubRule("A", true);
        FraudRule never = new StubRule("B", false);
        FraudRule alwaysC = new StubRule("C", true);
        FraudDetectionEngine engine = new FraudDetectionEngine(List.of(alwaysA, never, alwaysC));

        assertThat(engine.evaluate(context(oldAccount, "1.00")))
                .extracting(FraudSignal::ruleCode)
                .containsExactly("A", "C");
    }

    private static FraudCheckContext context(Account source, String amount) {
        return new FraudCheckContext(TransactionType.TRANSFER, source, null, new BigDecimal(amount), NOW);
    }

    private static Account account(Long id, Instant createdAt) {
        Account account = mock(Account.class);
        when(account.getId()).thenReturn(id);
        when(account.getCreatedAt()).thenReturn(createdAt);
        return account;
    }

    private record StubRule(String code, boolean fires) implements FraudRule {
        @Override
        public Optional<FraudSignal> evaluate(FraudCheckContext context) {
            return fires ? signal("stub " + code) : Optional.empty();
        }
    }
}
