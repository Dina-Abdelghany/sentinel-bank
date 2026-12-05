package com.dina.banking.exception;

import org.springframework.http.HttpStatus;

import java.util.Map;

/**
 * Base class for every error the API reports on purpose.
 * Each subclass fixes the HTTP status; {@code code} is a stable, machine-readable value
 * clients can switch on (the message is for humans and may change).
 */
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    protected ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    /** Extra fields added to the problem response. */
    public Map<String, Object> getProperties() {
        return Map.of();
    }
}
