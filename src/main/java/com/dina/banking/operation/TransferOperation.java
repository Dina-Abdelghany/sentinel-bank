package com.dina.banking.operation;

import com.dina.banking.exception.BusinessRuleException;
import com.dina.banking.exception.NotFoundException;
import com.dina.banking.model.Account;
import com.dina.banking.model.AuditAction;
import com.dina.banking.model.TransactionType;
import com.dina.banking.model.User;

import java.math.BigDecimal;
import java.util.Map;

/** Money moving between two accounts. The caller must own the source. Fraud-checked. */
public class TransferOperation extends MoneyOperation {

    private final String sourceNumber;
    private final String targetNumber;
    private Account source;
    private Account target;

    public TransferOperation(User initiator, String sourceNumber, String targetNumber, BigDecimal amount,
                             String idempotencyKey) {
        super(initiator, amount, idempotencyKey);
        // Fail fast, before touching the database.
        if (sourceNumber.equals(targetNumber)) {
            throw new BusinessRuleException("SAME_ACCOUNT_TRANSFER", "Source and target accounts must be different");
        }
        this.sourceNumber = sourceNumber;
        this.targetNumber = targetNumber;
    }

    @Override
    protected TransactionType type() {
        return TransactionType.TRANSFER;
    }

    @Override
    protected String sourceNumber() {
        return sourceNumber;
    }

    @Override
    protected String targetNumber() {
        return targetNumber;
    }

    @Override
    protected void lockAccounts(OperationContext context) {
        Map<String, Account> locked = context.lockInOrder(sourceNumber, targetNumber);
        source = locked.get(sourceNumber);
        target = locked.get(targetNumber);
        if (!source.isOwnedBy(initiator)) {
            throw new NotFoundException("Account", sourceNumber);
        }
    }

    @Override
    protected Account source() {
        return source;
    }

    @Override
    protected Account target() {
        return target;
    }

    @Override
    protected void validate() {
        source.ensureActive();
        target.ensureActive();
        ensureFunds(source);
    }

    @Override
    protected void applyBalanceChanges() {
        source.debit(amount);
        target.credit(amount);
    }

    @Override
    protected AuditAction completedAuditAction() {
        return AuditAction.TRANSFER_COMPLETED;
    }

    @Override
    protected String describe() {
        return amount + " from " + sourceNumber + " to " + targetNumber;
    }
}
