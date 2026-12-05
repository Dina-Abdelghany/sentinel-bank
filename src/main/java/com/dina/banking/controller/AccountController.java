package com.dina.banking.controller;

import com.dina.banking.dto.response.AccountResponse;
import com.dina.banking.service.AccountService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Accounts")
@RestController
@RequestMapping("/api/accounts")
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accountService;

    @Operation(summary = "Open a new account (max 3 per customer)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse open(@AuthenticationPrincipal Jwt jwt) {
        return accountService.open(jwt.getSubject());
    }

    @Operation(summary = "List my accounts")
    @GetMapping
    public List<AccountResponse> listMine(@AuthenticationPrincipal Jwt jwt) {
        return accountService.listMine(jwt.getSubject());
    }

    @Operation(summary = "Get one of my accounts")
    @GetMapping("/{accountNumber}")
    public AccountResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable String accountNumber) {
        return accountService.get(jwt.getSubject(), accountNumber);
    }
}
