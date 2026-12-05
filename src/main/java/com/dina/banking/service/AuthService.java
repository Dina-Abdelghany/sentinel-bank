package com.dina.banking.service;

import com.dina.banking.dto.request.ChangePasswordRequest;
import com.dina.banking.dto.request.LoginRequest;
import com.dina.banking.dto.request.RegisterRequest;
import com.dina.banking.dto.response.TokenResponse;
import com.dina.banking.model.User;

public interface AuthService {

    /** Creates a customer after checking uniqueness and minimum age. */
    User register(RegisterRequest request);

    /** Checks credentials, applies the lockout policy and issues a JWT. */
    TokenResponse login(LoginRequest request);

    void changePassword(String username, ChangePasswordRequest request);
}
