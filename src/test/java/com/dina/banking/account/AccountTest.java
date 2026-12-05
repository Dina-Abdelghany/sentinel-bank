package com.dina.banking.account;

import com.dina.banking.exception.BusinessRuleException;
import com.dina.banking.model.Account;
import com.dina.banking.model.AccountStatus;
import com.dina.banking.model.Role;
import com.dina.banking.model.User;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AccountTest {

    private final User owner = new User("dina", "Dina", "d@x.com", "01011111111", LocalDate.of(1998, 1, 1),
            "hash", Role.CUSTOMER, Instant.now());

    @Test
    void newAccountStartsActiveWithZeroBalance() {
        Account account = new Account("100000000001", owner, Instant.now());

        assertThat(account.getStatus()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(account.getBalance()).isEqualByComparingTo("0");
        assertThat(account.getCurrency()).isEqualTo("EGP");
    }

    @Test
    void debitAndCreditChangeTheBalance() {
        Account account = new Account("100000000001", owner, Instant.now());
        account.credit(new BigDecimal("100.00"));
        account.debit(new BigDecimal("40.50"));

        assertThat(account.getBalance()).isEqualByComparingTo("59.50");
    }

    @Test
    void cannotOverdraw() {
        Account account = new Account("100000000001", owner, Instant.now());
        account.credit(new BigDecimal("10.00"));

        assertThatThrownBy(() -> account.debit(new BigDecimal("10.01")))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("INSUFFICIENT_FUNDS");
        assertThat(account.getBalance()).isEqualByComparingTo("10.00");
    }

    @Test
    void frozenAccountCannotMoveMoney() {
        Account account = new Account("100000000001", owner, Instant.now());
        account.credit(new BigDecimal("10.00"));
        account.freeze();

        assertThatThrownBy(() -> account.credit(BigDecimal.ONE))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("ACCOUNT_NOT_ACTIVE");
        assertThatThrownBy(() -> account.debit(BigDecimal.ONE))
                .extracting("code").isEqualTo("ACCOUNT_NOT_ACTIVE");
    }

    @Test
    void freezeAndUnfreezeAreNotRepeatable() {
        Account account = new Account("100000000001", owner, Instant.now());

        assertThatThrownBy(account::unfreeze).extracting("code").isEqualTo("ACCOUNT_NOT_FROZEN");
        account.freeze();
        assertThatThrownBy(account::freeze).extracting("code").isEqualTo("ACCOUNT_ALREADY_FROZEN");
        account.unfreeze();
        assertThat(account.isActive()).isTrue();
    }
}
