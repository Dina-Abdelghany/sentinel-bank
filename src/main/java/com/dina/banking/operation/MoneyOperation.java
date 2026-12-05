package com.dina.banking.operation;

import com.dina.banking.dto.response.TransactionResult;
import com.dina.banking.exception.BadRequestException;
import com.dina.banking.exception.BusinessRuleException;
import com.dina.banking.exception.ConflictException;
import com.dina.banking.exception.FraudDetectedException;
import com.dina.banking.fraud.FraudCheckContext;
import com.dina.banking.fraud.FraudSignal;
import com.dina.banking.model.Account;
import com.dina.banking.model.AuditAction;
import com.dina.banking.model.Transaction;
import com.dina.banking.model.TransactionStatus;
import com.dina.banking.model.TransactionType;
import com.dina.banking.model.User;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * <b>Template Method pattern.</b> Deposits, withdrawals and transfers all follow the same
 * algorithm; only a few steps differ. {@link #execute} fixes the order of the steps (and is
 * {@code final}, so no subclass can skip the locking or the fraud check); subclasses fill in
 * the steps that vary.
 *
 * <pre>
 *  1. idempotency key already used?      → return the original result
 *  2. lock the accounts                  ← lockAccounts()          (varies)
 *  3. idempotency key again              (a twin request may have committed while we waited)
 *  4. business validation                ← validate()              (varies)
 *  5. fraud check, if this type needs it ← requiresFraudCheck()    (hook, default true)
 *  6. move the money                     ← applyBalanceChanges()   (varies)
 *  7. save the transaction + audit entry
 * </pre>
 *
 * The caller runs {@link #execute} inside a database transaction.
 */
public abstract class MoneyOperation {

    private static final int MAX_IDEMPOTENCY_KEY_LENGTH = 100;
    private static final int MAX_REASON_LENGTH = 500;

    protected final User initiator;
    protected final BigDecimal amount;
    protected final String idempotencyKey;

    protected MoneyOperation(User initiator, BigDecimal amount, String idempotencyKey) {
        this.initiator = initiator;
        this.amount = normalizeAmount(amount);
        this.idempotencyKey = normalizeKey(idempotencyKey);
    }

    /** The template method: the fixed skeleton of every money movement. */
    public final TransactionResult execute(OperationContext context) {
        Optional<TransactionResult> replay = findReplay(context);
        if (replay.isPresent()) {
            return replay.get();
        }

        lockAccounts(context);

        replay = findReplay(context);
        if (replay.isPresent()) {
            return replay.get();
        }

        validate();

        Instant now = context.getClock().instant();
        if (requiresFraudCheck()) {
            List<FraudSignal> signals = context.getFraudDetectionEngine()
                    .evaluate(new FraudCheckContext(type(), source(), target(), amount, now));
            if (!signals.isEmpty()) {
                throw block(context, signals, now);
            }
        }

        applyBalanceChanges();

        Transaction saved = context.getTransactionRepository().save(
                Transaction.completed(type(), source(), target(), amount, initiator, idempotencyKey, now));
        context.getAuditService().record(completedAuditAction(), initiator.getUsername(), saved.getReference(),
                describe());
        return new TransactionResult(context.getTransactionMapper().toResponse(saved), false);
    }

    // ------------------------------------------------------------ steps that vary

    protected abstract TransactionType type();

    /** Account numbers as sent by the client, used to compare a retried request with the original. */
    protected abstract String sourceNumber();

    protected abstract String targetNumber();

    /** Lock the involved account rows and keep references to them. */
    protected abstract void lockAccounts(OperationContext context);

    /** The locked source account, or null for a deposit. */
    protected abstract Account source();

    /** The locked target account, or null for a withdrawal. */
    protected abstract Account target();

    /** Business rules checked after locking, so they see the current balance and status. */
    protected abstract void validate();

    protected abstract void applyBalanceChanges();

    protected abstract AuditAction completedAuditAction();

    /** Short human-readable summary for the audit trail. */
    protected abstract String describe();

    /** Hook: subclasses override it to opt out of fraud checks (deposits do). */
    protected boolean requiresFraudCheck() {
        return true;
    }

    // ------------------------------------------------------------ shared helpers for subclasses

    protected void ensureFunds(Account account) {
        if (!account.canCover(amount)) {
            throw new BusinessRuleException("INSUFFICIENT_FUNDS",
                    "Insufficient funds in account " + account.getAccountNumber());
        }
    }

    // ------------------------------------------------------------ fixed steps

    /**
     * Returns the earlier result when this key was already used for the same request,
     * and rejects the key when it was used for a different one.
     */
    private Optional<TransactionResult> findReplay(OperationContext context) {
        if (idempotencyKey == null) {
            return Optional.empty();
        }
        return context.getTransactionRepository()
                .findByInitiatedByIdAndIdempotencyKey(initiator.getId(), idempotencyKey)
                .map(existing -> {
                    if (!existing.matches(type(), sourceNumber(), targetNumber(), amount)) {
                        throw new ConflictException("IDEMPOTENCY_KEY_REUSED",
                                "This Idempotency-Key was already used for a different request");
                    }
                    if (existing.getStatus() == TransactionStatus.BLOCKED) {
                        throw new FraudDetectedException(existing.getReference(),
                                context.getFraudAlertService().rulesFor(existing));
                    }
                    return new TransactionResult(context.getTransactionMapper().toResponse(existing), true);
                });
    }

    /**
     * Saves the attempt as BLOCKED with a fraud alert and an audit entry, then returns the
     * exception to throw. The service method is annotated with
     * {@code noRollbackFor = FraudDetectedException.class}, so this evidence is committed.
     */
    private FraudDetectedException block(OperationContext context, List<FraudSignal> signals, Instant now) {
        String reason = truncate(signals.stream().map(FraudSignal::reason).collect(Collectors.joining("; ")));
        Transaction blocked = context.getTransactionRepository().save(
                Transaction.blocked(type(), source(), target(), amount, initiator, idempotencyKey, reason, now));
        context.getFraudAlertService().raise(blocked, signals);
        List<String> rules = signals.stream().map(FraudSignal::ruleCode).toList();
        context.getAuditService().record(AuditAction.TRANSACTION_BLOCKED, initiator.getUsername(),
                blocked.getReference(), String.join(",", rules));
        return new FraudDetectedException(blocked.getReference(), rules);
    }

    private static BigDecimal normalizeAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new BadRequestException("INVALID_AMOUNT", "Amount must be positive");
        }
        if (amount.stripTrailingZeros().scale() > 2) {
            throw new BadRequestException("INVALID_AMOUNT", "Amount can have at most two decimal places");
        }
        return amount.setScale(2, RoundingMode.UNNECESSARY);
    }

    private static String normalizeKey(String key) {
        if (key == null || key.isBlank()) {
            return null;
        }
        String trimmed = key.trim();
        if (trimmed.length() > MAX_IDEMPOTENCY_KEY_LENGTH) {
            throw new BadRequestException("INVALID_IDEMPOTENCY_KEY",
                    "Idempotency-Key must be at most " + MAX_IDEMPOTENCY_KEY_LENGTH + " characters");
        }
        return trimmed;
    }

    private static String truncate(String value) {
        return value.length() <= MAX_REASON_LENGTH ? value : value.substring(0, MAX_REASON_LENGTH - 3) + "...";
    }
}
