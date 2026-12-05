package com.dina.banking.support;

import com.dina.banking.repository.AccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/** Random 12-digit account numbers, so numbers can't be guessed by counting. */
@Component
@RequiredArgsConstructor
public class AccountNumberGenerator {

    private static final int LENGTH = 12;
    private static final int MAX_ATTEMPTS = 10;

    private final SecureRandom random = new SecureRandom();
    private final AccountRepository accountRepository;

    public String next() {
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            StringBuilder number = new StringBuilder(LENGTH);
            number.append(1 + random.nextInt(9));
            while (number.length() < LENGTH) {
                number.append(random.nextInt(10));
            }
            String candidate = number.toString();
            if (!accountRepository.existsByAccountNumber(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Could not generate a unique account number");
    }
}
