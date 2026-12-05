package com.dina.banking.service.impl;

import com.dina.banking.dto.request.TransferRequest;
import com.dina.banking.dto.response.PageResponse;
import com.dina.banking.dto.response.TransactionResponse;
import com.dina.banking.dto.response.TransactionResult;
import com.dina.banking.exception.FraudDetectedException;
import com.dina.banking.exception.NotFoundException;
import com.dina.banking.mapper.TransactionMapper;
import com.dina.banking.model.Account;
import com.dina.banking.model.Transaction;
import com.dina.banking.model.User;
import com.dina.banking.operation.DepositOperation;
import com.dina.banking.operation.OperationContext;
import com.dina.banking.operation.TransferOperation;
import com.dina.banking.operation.WithdrawalOperation;
import com.dina.banking.repository.TransactionRepository;
import com.dina.banking.service.AccountService;
import com.dina.banking.service.TransactionService;
import com.dina.banking.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * Owns the database transaction for each money movement. The steps themselves live in the
 * operation classes (Template Method, see {@link com.dina.banking.operation.MoneyOperation}).
 *
 * <p>{@code noRollbackFor = FraudDetectedException.class}: when the fraud engine blocks a
 * withdrawal or transfer, the BLOCKED transaction, its alert and the audit entry are committed
 * even though the request fails. Balances are untouched because the money step never ran.
 */
@Service
@RequiredArgsConstructor
public class TransactionServiceImpl implements TransactionService {

    private final UserService userService;
    private final AccountService accountService;
    private final TransactionRepository transactionRepository;
    private final TransactionMapper mapper;
    private final OperationContext operationContext;

    @Override
    @Transactional
    public TransactionResult deposit(String username, String accountNumber, BigDecimal amount, String idempotencyKey) {
        User user = userService.getActiveUser(username);
        return new DepositOperation(user, accountNumber, amount, idempotencyKey).execute(operationContext);
    }

    @Override
    @Transactional(noRollbackFor = FraudDetectedException.class)
    public TransactionResult withdraw(String username, String accountNumber, BigDecimal amount, String idempotencyKey) {
        User user = userService.getActiveUser(username);
        return new WithdrawalOperation(user, accountNumber, amount, idempotencyKey).execute(operationContext);
    }

    @Override
    @Transactional(noRollbackFor = FraudDetectedException.class)
    public TransactionResult transfer(String username, TransferRequest request, String idempotencyKey) {
        User user = userService.getActiveUser(username);
        return new TransferOperation(user, request.sourceAccountNumber(), request.targetAccountNumber(),
                request.amount(), idempotencyKey).execute(operationContext);
    }

    @Override
    @Transactional(readOnly = true)
    public TransactionResponse get(String username, String reference) {
        User user = userService.getActiveUser(username);
        Transaction transaction = transactionRepository.findByReference(reference)
                .orElseThrow(() -> new NotFoundException("Transaction", reference));
        if (!user.isAdmin() && !involvesAccountOf(transaction, user)) {
            throw new NotFoundException("Transaction", reference);
        }
        return mapper.toResponse(transaction);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<TransactionResponse> history(String username, String accountNumber, Pageable pageable) {
        User user = userService.getActiveUser(username);
        Account account = accountService.getAccessible(user, accountNumber);
        return PageResponse.from(transactionRepository.findByAccount(account.getId(), pageable).map(mapper::toResponse));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<TransactionResponse> listAll(Pageable pageable) {
        return PageResponse.from(transactionRepository.findAll(pageable).map(mapper::toResponse));
    }

    private static boolean involvesAccountOf(Transaction transaction, User user) {
        return (transaction.getSourceAccount() != null && transaction.getSourceAccount().isOwnedBy(user))
                || (transaction.getTargetAccount() != null && transaction.getTargetAccount().isOwnedBy(user));
    }
}
