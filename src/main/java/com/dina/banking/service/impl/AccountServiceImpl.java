package com.dina.banking.service.impl;

import com.dina.banking.dto.response.AccountResponse;
import com.dina.banking.exception.BusinessRuleException;
import com.dina.banking.exception.NotFoundException;
import com.dina.banking.mapper.AccountMapper;
import com.dina.banking.model.Account;
import com.dina.banking.model.AuditAction;
import com.dina.banking.model.User;
import com.dina.banking.repository.AccountRepository;
import com.dina.banking.service.AccountService;
import com.dina.banking.service.AuditService;
import com.dina.banking.service.UserService;
import com.dina.banking.support.AccountNumberGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

/**
 * Opening accounts, reading them, and freezing/unfreezing them (admin).
 * <p>
 * Ownership is checked here, in one place ({@link #getAccessible}), and reused by the
 * transaction history.
 */
@Service
@RequiredArgsConstructor
public class AccountServiceImpl implements AccountService {

    static final int MAX_ACCOUNTS_PER_CUSTOMER = 3;

    private final AccountRepository accountRepository;
    private final AccountNumberGenerator accountNumberGenerator;
    private final AccountMapper accountMapper;
    private final UserService userService;
    private final AuditService auditService;
    private final Clock clock;

    @Override
    @Transactional
    public AccountResponse open(String username) {
        User owner = userService.getActiveUser(username);
        // Business rule: a customer can hold a limited number of accounts.
        if (accountRepository.countByOwnerId(owner.getId()) >= MAX_ACCOUNTS_PER_CUSTOMER) {
            throw new BusinessRuleException("ACCOUNT_LIMIT_REACHED",
                    "A customer can have at most " + MAX_ACCOUNTS_PER_CUSTOMER + " accounts");
        }
        Account account = accountRepository.save(new Account(accountNumberGenerator.next(), owner, clock.instant()));
        auditService.record(AuditAction.ACCOUNT_OPENED, username, account.getAccountNumber(), null);
        return accountMapper.toResponse(account);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccountResponse> listMine(String username) {
        User owner = userService.getActiveUser(username);
        return accountRepository.findByOwnerIdOrderByCreatedAtAsc(owner.getId()).stream()
                .map(accountMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public AccountResponse get(String username, String accountNumber) {
        User caller = userService.getActiveUser(username);
        return accountMapper.toResponse(getAccessible(caller, accountNumber));
    }

    @Override
    @Transactional
    public AccountResponse freeze(String adminUsername, String accountNumber) {
        Account account = find(accountNumber);
        account.freeze();
        auditService.record(AuditAction.ACCOUNT_FROZEN, adminUsername, accountNumber, null);
        return accountMapper.toResponse(account);
    }

    @Override
    @Transactional
    public AccountResponse unfreeze(String adminUsername, String accountNumber) {
        Account account = find(accountNumber);
        account.unfreeze();
        auditService.record(AuditAction.ACCOUNT_UNFROZEN, adminUsername, accountNumber, null);
        return accountMapper.toResponse(account);
    }

    /** Customers see only their own accounts; admins see all. */
    @Override
    public Account getAccessible(User caller, String accountNumber) {
        Account account = find(accountNumber);
        if (!caller.isAdmin() && !account.isOwnedBy(caller)) {
            // Answer exactly like a missing account, so callers can't probe which numbers exist.
            throw new NotFoundException("Account", accountNumber);
        }
        return account;
    }

    private Account find(String accountNumber) {
        return accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new NotFoundException("Account", accountNumber));
    }
}
