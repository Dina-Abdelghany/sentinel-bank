package com.dina.banking.operation;

import com.dina.banking.exception.NotFoundException;
import com.dina.banking.fraud.FraudDetectionEngine;
import com.dina.banking.mapper.TransactionMapper;
import com.dina.banking.model.Account;
import com.dina.banking.model.User;
import com.dina.banking.repository.AccountRepository;
import com.dina.banking.repository.TransactionRepository;
import com.dina.banking.service.AuditService;
import com.dina.banking.service.FraudAlertService;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

/**
 * The collaborators every {@link MoneyOperation} needs, handed to it in one object.
 * Operations are plain objects created per request, so they get their dependencies from here
 * instead of being Spring beans themselves.
 */
@Getter
@Component
@RequiredArgsConstructor
public class OperationContext {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final FraudDetectionEngine fraudDetectionEngine;
    private final FraudAlertService fraudAlertService;
    private final AuditService auditService;
    private final TransactionMapper transactionMapper;
    private final Clock clock;

    /**
     * SELECT ... FOR UPDATE on one account the caller must own. Someone else's account
     * is reported exactly like a missing one, so account numbers can't be probed.
     */
    Account lockOwnedAccount(User owner, String accountNumber) {
        Account account = lock(accountNumber);
        if (!account.isOwnedBy(owner)) {
            throw new NotFoundException("Account", accountNumber);
        }
        return account;
    }

    /**
     * Locks several accounts, always in ascending account-number order whatever the transfer
     * direction. Two opposite transfers therefore request the locks in the same order and
     * can never deadlock.
     */
    Map<String, Account> lockInOrder(String... accountNumbers) {
        Map<String, Account> locked = new HashMap<>();
        Stream.of(accountNumbers).sorted().distinct()
                .forEach(number -> locked.put(number, lock(number)));
        return locked;
    }

    private Account lock(String accountNumber) {
        return accountRepository.findByAccountNumberForUpdate(accountNumber)
                .orElseThrow(() -> new NotFoundException("Account", accountNumber));
    }
}
