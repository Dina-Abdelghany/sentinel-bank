package com.dina.banking.service.impl;

import com.dina.banking.dto.request.ChangePasswordRequest;
import com.dina.banking.dto.request.LoginRequest;
import com.dina.banking.dto.request.RegisterRequest;
import com.dina.banking.dto.response.TokenResponse;
import com.dina.banking.exception.AuthenticationFailedException;
import com.dina.banking.exception.BusinessRuleException;
import com.dina.banking.exception.ConflictException;
import com.dina.banking.exception.ForbiddenException;
import com.dina.banking.exception.UserLockedException;
import com.dina.banking.model.AuditAction;
import com.dina.banking.model.Role;
import com.dina.banking.model.User;
import com.dina.banking.repository.UserRepository;
import com.dina.banking.security.JwtService;
import com.dina.banking.security.SecurityProperties;
import com.dina.banking.service.AuditService;
import com.dina.banking.service.AuthService;
import com.dina.banking.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.Locale;

/**
 * Registration, login with temporary lockout, and password change.
 * <p>
 * Passwords are hashed with BCrypt and never compared in plain text. Login returns the same
 * error for an unknown username and a wrong password, so the endpoint can't be used to find out
 * who has an account.
 */
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final int MINIMUM_AGE = 18;

    private final UserRepository userRepository;
    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final SecurityProperties securityProperties;
    private final AuditService auditService;
    private final Clock clock;

    @Override
    @Transactional
    public User register(RegisterRequest request) {
        // Normalize first so "Dina@X.com" and "dina@x.com" count as the same email.
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByUsername(request.username())) {
            throw new ConflictException("USERNAME_TAKEN", "Username is already taken");
        }
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("EMAIL_TAKEN", "Email is already registered");
        }
        if (userRepository.existsByPhoneNumber(request.phoneNumber())) {
            throw new ConflictException("PHONE_TAKEN", "Phone number is already registered");
        }
        // The age rule lives here, not in the DTO, because it depends on "today" (the injected clock).
        LocalDate today = LocalDate.now(clock.withZone(ZoneOffset.UTC));
        if (Period.between(request.dateOfBirth(), today).getYears() < MINIMUM_AGE) {
            throw new BusinessRuleException("UNDERAGE", "You must be at least " + MINIMUM_AGE + " years old");
        }

        User user = userRepository.save(new User(request.username(), request.fullName().trim(), email,
                request.phoneNumber(), request.dateOfBirth(), passwordEncoder.encode(request.password()),
                Role.CUSTOMER, clock.instant())); // self-registration always creates customers, never admins
        auditService.record(AuditAction.USER_REGISTERED, user.getUsername(), user.getUsername(), null);
        return user;
    }

    /**
     * Failed attempts and lockouts must be saved even though the method ends with an exception,
     * hence noRollbackFor. The same generic error is returned for unknown users and wrong
     * passwords so the endpoint cannot be used to discover usernames.
     */
    @Override
    @Transactional(noRollbackFor = {AuthenticationFailedException.class, UserLockedException.class})
    public TokenResponse login(LoginRequest request) {
        Instant now = clock.instant();
        User user = userRepository.findByUsername(request.username()).orElse(null);
        if (user == null) {
            auditService.record(AuditAction.LOGIN_FAILED, request.username(), request.username(), "unknown user");
            throw new AuthenticationFailedException();
        }
        // A locked user is refused even with the right password, until the lock expires.
        if (user.isLockedAt(now)) {
            throw new UserLockedException(user.getLockedUntil());
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            boolean locked = user.registerFailedLogin(securityProperties.maxFailedLogins(),
                    securityProperties.lockDuration(), now);
            auditService.record(AuditAction.LOGIN_FAILED, user.getUsername(), user.getUsername(), "wrong password");
            if (locked) {
                auditService.record(AuditAction.USER_LOCKED, user.getUsername(), user.getUsername(),
                        "locked until " + user.getLockedUntil());
                throw new UserLockedException(user.getLockedUntil());
            }
            throw new AuthenticationFailedException();
        }
        // Checked only after the password, so "disabled" is never revealed to someone guessing.
        if (!user.isEnabled()) {
            throw new ForbiddenException("USER_DISABLED", "This user has been disabled");
        }

        user.registerSuccessfulLogin(); // resets the failed-attempt counter
        auditService.record(AuditAction.LOGIN_SUCCEEDED, user.getUsername(), user.getUsername(), null);
        JwtService.IssuedToken token = jwtService.issue(user);
        return TokenResponse.bearer(token.value(), token.expiresInSeconds());
    }

    @Override
    @Transactional
    public void changePassword(String username, ChangePasswordRequest request) {
        User user = userService.getActiveUser(username);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BusinessRuleException("WRONG_CURRENT_PASSWORD", "Current password is incorrect");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new BusinessRuleException("PASSWORD_REUSED", "New password must differ from the current one");
        }
        user.changePasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        auditService.record(AuditAction.PASSWORD_CHANGED, username, username, null);
    }
}
