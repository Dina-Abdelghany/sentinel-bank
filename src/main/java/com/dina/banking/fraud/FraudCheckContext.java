package com.dina.banking.fraud;

import com.dina.banking.model.Account;
import com.dina.banking.model.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Everything a rule may look at. Accounts are already locked by the caller, so rules see
 * the same state the transaction will be applied to.
 *
 * @param target null for withdrawals
 */
public record FraudCheckContext(TransactionType type, Account source, Account target, BigDecimal amount,
                                Instant now) {
}
