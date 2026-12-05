package com.dina.banking.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record RegisterRequest(
        @NotBlank
        @Pattern(regexp = "^[A-Za-z][A-Za-z0-9_]{2,29}$",
                message = "must be 3-30 characters, start with a letter and contain only letters, digits or _")
        String username,

        @NotBlank @Size(max = 100)
        String fullName,

        @NotBlank @Email @Size(max = 254)
        String email,

        @NotBlank
        @Pattern(regexp = "^01[0125]\\d{8}$", message = "must be a valid Egyptian mobile number (01XXXXXXXXX)")
        String phoneNumber,

        @NotNull @Past
        LocalDate dateOfBirth,

        @NotBlank @Size(min = 8, max = 72)
        @Pattern(regexp = PasswordRules.PATTERN, message = PasswordRules.MESSAGE)
        String password) {
}
