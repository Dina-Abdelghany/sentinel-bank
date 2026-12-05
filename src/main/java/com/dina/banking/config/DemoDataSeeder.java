package com.dina.banking.config;

import com.dina.banking.model.Account;
import com.dina.banking.model.Role;
import com.dina.banking.model.User;
import com.dina.banking.repository.AccountRepository;
import com.dina.banking.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Local profile only: creates demo users so the API can be tried in Swagger right away.
 * Accounts are back-dated a few days so the new-account fraud rule doesn't fire on every demo call.
 */
@Slf4j
@Component
@Profile("local")
@RequiredArgsConstructor
public class DemoDataSeeder implements ApplicationRunner {

    static final String DEMO_PASSWORD = "Password123";

    private final UserRepository userRepository;
    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.existsByUsername("admin")) {
            return;
        }
        Instant created = clock.instant().minus(Duration.ofDays(7));
        createUser("admin", "Bank Admin", "admin@bank.local", "01000000000", Role.ADMIN, created);
        User dina = createUser("dina", "Dina Abdelghany", "dina@bank.local", "01011111111", Role.CUSTOMER, created);
        User omar = createUser("omar", "Omar Hassan", "omar@bank.local", "01222222222", Role.CUSTOMER, created);

        Account dinaAccount = new DemoAccount("100000000001", dina, created, new BigDecimal("25000.00")).build();
        Account omarAccount = new DemoAccount("100000000002", omar, created, new BigDecimal("5000.00")).build();
        accountRepository.save(dinaAccount);
        accountRepository.save(omarAccount);
        log.info("Demo data ready: users admin / dina / omar, password '{}', accounts 100000000001 and 100000000002",
                DEMO_PASSWORD);
    }

    private User createUser(String username, String fullName, String email, String phone, Role role, Instant created) {
        return userRepository.save(new User(username, fullName, email, phone, LocalDate.of(1998, 5, 20),
                passwordEncoder.encode(DEMO_PASSWORD), role, created));
    }

    /** Opening balance for demo accounts only; real money enters through deposits. */
    private record DemoAccount(String number, User owner, Instant created, BigDecimal openingBalance) {
        Account build() {
            Account account = new Account(number, owner, created);
            account.credit(openingBalance);
            return account;
        }
    }
}
