package com.dina.banking.dto.response;

import com.dina.banking.model.Role;

import java.time.Instant;
import java.time.LocalDate;

public record UserResponse(
        Long id,
        String username,
        String fullName,
        String email,
        String phoneNumber,
        LocalDate dateOfBirth,
        Role role,
        boolean enabled,
        Instant createdAt) {
}
