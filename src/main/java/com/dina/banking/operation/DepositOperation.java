package com.dina.banking.operation;

import com.dina.banking.model.Account;
import com.dina.banking.model.AuditAction;
import com.dina.banking.model.TransactionType;
import com.dina.banking.model.User;

import java.math.BigDecimal;

/** Money coming in: one account, no fraud check. */
public class DepositOperation extends MoneyOperation {

    private final String accountNumber;
    private Account account;

    public DepositOperation(User initiator, String accountNumber, BigDecimal amount, String idempotencyKey) {
        super(initiator, amount, idempotencyKey);
        this.accountNumber = accountNumber;
    }

    @Override
    protected TransactionType type() {
        return TransactionType.DEPOSIT;
    }

    @Override
    protected String sourceNumber() {
        return null;
    }

    @Override
    protected String targetNumber() {
        return accountNumber;
    }

    @Override
    protected void lockAccounts(OperationContext context) {
        account = context.lockOwnedAccount(initiator, accountNumber);
    }

    @Override
    protected Account source() {
        return null;
    }

    @Override
    protected Account target() {
        return account;
    }

    @Override
    protected void validate() {
        account.ensureActive();
    }

    /** Hook override: a deposit can't drain an account, so it skips the fraud engine. */
    @Override
    protected boolean requiresFraudCheck() {
        return false;
    }

    @Override
    protected void applyBalanceChanges() {
        account.credit(amount);
    }

    @Override
    protected AuditAction completedAuditAction() {
        return AuditAction.DEPOSIT_COMPLETED;
    }

    @Override
    protected String describe() {
        return amount + " to " + accountNumber;
    }
}
