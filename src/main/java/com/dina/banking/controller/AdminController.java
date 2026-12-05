package com.dina.banking.controller;

import com.dina.banking.dto.request.ReviewRequest;
import com.dina.banking.dto.response.AccountResponse;
import com.dina.banking.dto.response.AuditLogResponse;
import com.dina.banking.dto.response.FraudAlertResponse;
import com.dina.banking.dto.response.PageResponse;
import com.dina.banking.dto.response.TransactionResponse;
import com.dina.banking.dto.response.UserResponse;
import com.dina.banking.model.AlertStatus;
import com.dina.banking.model.AuditAction;
import com.dina.banking.service.AccountService;
import com.dina.banking.service.AdminUserService;
import com.dina.banking.service.AuditService;
import com.dina.banking.service.FraudAlertService;
import com.dina.banking.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Everything under /api/admin requires ROLE_ADMIN (enforced in SecurityConfig). */
@Tag(name = "Admin")
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminUserService adminUserService;
    private final AccountService accountService;
    private final FraudAlertService fraudAlertService;
    private final TransactionService transactionService;
    private final AuditService auditService;

    @Operation(summary = "List users")
    @GetMapping("/users")
    public PageResponse<UserResponse> users(@PageableDefault(size = 20, sort = "createdAt") Pageable pageable) {
        return adminUserService.list(pageable);
    }

    @Operation(summary = "Disable a user (existing tokens stop working immediately)")
    @PostMapping("/users/{username}/disable")
    public UserResponse disableUser(@AuthenticationPrincipal Jwt jwt, @PathVariable String username) {
        return adminUserService.setEnabled(jwt.getSubject(), username, false);
    }

    @Operation(summary = "Re-enable a user")
    @PostMapping("/users/{username}/enable")
    public UserResponse enableUser(@AuthenticationPrincipal Jwt jwt, @PathVariable String username) {
        return adminUserService.setEnabled(jwt.getSubject(), username, true);
    }

    @Operation(summary = "Freeze an account")
    @PostMapping("/accounts/{accountNumber}/freeze")
    public AccountResponse freeze(@AuthenticationPrincipal Jwt jwt, @PathVariable String accountNumber) {
        return accountService.freeze(jwt.getSubject(), accountNumber);
    }

    @Operation(summary = "Unfreeze an account")
    @PostMapping("/accounts/{accountNumber}/unfreeze")
    public AccountResponse unfreeze(@AuthenticationPrincipal Jwt jwt, @PathVariable String accountNumber) {
        return accountService.unfreeze(jwt.getSubject(), accountNumber);
    }

    @Operation(summary = "All transactions, newest first")
    @GetMapping("/transactions")
    public PageResponse<TransactionResponse> transactions(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return transactionService.listAll(pageable);
    }

    @Operation(summary = "Fraud alerts, optionally filtered by status")
    @GetMapping("/fraud-alerts")
    public PageResponse<FraudAlertResponse> fraudAlerts(
            @RequestParam(required = false) AlertStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return fraudAlertService.search(status, pageable);
    }

    @Operation(summary = "Review a fraud alert",
            description = "CONFIRM freezes the source account; DISMISS marks the alert as a false positive.")
    @PostMapping("/fraud-alerts/{id}/review")
    public FraudAlertResponse review(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                     @Valid @RequestBody ReviewRequest request) {
        return fraudAlertService.review(id, request, jwt.getSubject());
    }

    @Operation(summary = "Audit trail, optionally filtered by action")
    @GetMapping("/audit-logs")
    public PageResponse<AuditLogResponse> auditLogs(
            @RequestParam(required = false) AuditAction action,
            @PageableDefault(size = 50, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return auditService.search(action, pageable);
    }
}
