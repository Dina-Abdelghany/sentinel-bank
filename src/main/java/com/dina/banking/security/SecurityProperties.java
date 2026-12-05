package com.dina.banking.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * @param jwtSecret         HMAC-SHA256 key, at least 32 bytes. Injected from JWT_SECRET outside local runs.
 * @param jwtIssuer         value of the "iss" claim, checked on every request
 * @param accessTokenTtl    lifetime of an access token
 * @param maxFailedLogins   failed attempts before the user is temporarily locked
 * @param lockDuration      how long the lock lasts
 */
@ConfigurationProperties(prefix = "banking.security")
public record SecurityProperties(
        String jwtSecret,
        String jwtIssuer,
        Duration accessTokenTtl,
        int maxFailedLogins,
        Duration lockDuration) {

    public SecurityProperties {
        if (jwtSecret == null || jwtSecret.getBytes(java.nio.charset.StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("banking.security.jwt-secret must be at least 32 bytes");
        }
    }
}
