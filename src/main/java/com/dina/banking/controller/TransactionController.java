package com.dina.banking.controller;

import com.dina.banking.dto.request.AmountRequest;
import com.dina.banking.dto.request.TransferRequest;
import com.dina.banking.dto.response.PageResponse;
import com.dina.banking.dto.response.TransactionResponse;
import com.dina.banking.dto.response.TransactionResult;
import com.dina.banking.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * Deposits, withdrawals, transfers and transaction history.
 * <p>
 * Money-moving endpoints accept an optional {@code Idempotency-Key} header. A new transaction
 * returns 201; a retry with the same key returns 200 with {@code Idempotent-Replayed: true}
 * and the original body.
 */
@Tag(name = "Transactions")
@RestController
@RequiredArgsConstructor
public class TransactionController {

    static final String IDEMPOTENCY_HEADER = "Idempotency-Key";
    static final String REPLAYED_HEADER = "Idempotent-Replayed";
    private static final String KEY_DESCRIPTION =
            "Optional client-generated key (e.g. a UUID). Retrying with the same key returns the original result "
                    + "instead of moving money twice.";

    private final TransactionService transactionService;

    @Operation(summary = "Deposit into one of my accounts")
    @PostMapping("/api/accounts/{accountNumber}/deposits")
    public ResponseEntity<TransactionResponse> deposit(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String accountNumber,
            @Parameter(description = KEY_DESCRIPTION) @RequestHeader(value = IDEMPOTENCY_HEADER, required = false) String key,
            @Valid @RequestBody AmountRequest request) {
        return respond(transactionService.deposit(jwt.getSubject(), accountNumber, request.amount(), key));
    }

    @Operation(summary = "Withdraw from one of my accounts (fraud-checked)")
    @PostMapping("/api/accounts/{accountNumber}/withdrawals")
    public ResponseEntity<TransactionResponse> withdraw(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String accountNumber,
            @Parameter(description = KEY_DESCRIPTION) @RequestHeader(value = IDEMPOTENCY_HEADER, required = false) String key,
            @Valid @RequestBody AmountRequest request) {
        return respond(transactionService.withdraw(jwt.getSubject(), accountNumber, request.amount(), key));
    }

    @Operation(summary = "Transfer from one of my accounts to any account (fraud-checked)")
    @PostMapping("/api/transfers")
    public ResponseEntity<TransactionResponse> transfer(
            @AuthenticationPrincipal Jwt jwt,
            @Parameter(description = KEY_DESCRIPTION) @RequestHeader(value = IDEMPOTENCY_HEADER, required = false) String key,
            @Valid @RequestBody TransferRequest request) {
        return respond(transactionService.transfer(jwt.getSubject(), request, key));
    }

    @Operation(summary = "Transaction history of one of my accounts (newest first)")
    @GetMapping("/api/accounts/{accountNumber}/transactions")
    public PageResponse<TransactionResponse> history(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String accountNumber,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return transactionService.history(jwt.getSubject(), accountNumber, pageable);
    }

    @Operation(summary = "Get a transaction I am part of")
    @GetMapping("/api/transactions/{reference}")
    public TransactionResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable String reference) {
        return transactionService.get(jwt.getSubject(), reference);
    }

    /** 201 for a new transaction, 200 plus a marker header when an earlier result is replayed. */
    private static ResponseEntity<TransactionResponse> respond(TransactionResult result) {
        if (result.replayed()) {
            return ResponseEntity.ok().header(REPLAYED_HEADER, "true").body(result.transaction());
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(result.transaction());
    }
}
