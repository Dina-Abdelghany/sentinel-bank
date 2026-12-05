package com.dina.banking.operation;

import com.dina.banking.model.Account;
import com.dina.banking.model.AuditAction;
import com.dina.banking.model.TransactionType;
import com.dina.banking.model.User;

import java.math.BigDecimal;

/** Money going out of one account. Fraud-checked. */
public class WithdrawalOperation extends MoneyOperation {

    private final String accountNumber;
    private Account account;

    public WithdrawalOperation(User initiator, String accountNumber, BigDecimal amount, String idempotencyKey) {
        super(initiator, amount, idempotencyKey);
        this.accountNumber = accountNumber;
    }

    @Override
    protected TransactionType type() {
        return TransactionType.WITHDRAWAL;
    }

    @Override
    protected String sourceNumber() {
        return accountNumber;
    }

    @Override
    protected String targetNumber() {
        return null;
    }

    @Override
    protected void lockAccounts(OperationContext context) {
        account = context.lockOwnedAccount(initiator, accountNumber);
    }

    @Override
    protected Account source() {
        return account;
    }

    @Override
    protected Account target() {
        return null;
    }

    @Override
    protected void validate() {
        account.ensureActive();
        ensureFunds(account);
    }

    @Override
    protected void applyBalanceChanges() {
        account.debit(amount);
    }

    @Override
    protected AuditAction completedAuditAction() {
        return AuditAction.WITHDRAWAL_COMPLETED;
    }

    @Override
    protected String describe() {
        return amount + " from " + accountNumber;
    }
}
