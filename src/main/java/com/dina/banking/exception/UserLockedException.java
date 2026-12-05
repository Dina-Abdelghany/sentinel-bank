package com.dina.banking.exception;

import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.Map;

public class UserLockedException extends ApiException {

    private final Instant lockedUntil;

    public UserLockedException(Instant lockedUntil) {
        super(HttpStatus.LOCKED, "USER_LOCKED", "Too many failed login attempts. Try again later.");
        this.lockedUntil = lockedUntil;
    }

    @Override
    public Map<String, Object> getProperties() {
        return Map.of("lockedUntil", lockedUntil.toString());
    }
}
