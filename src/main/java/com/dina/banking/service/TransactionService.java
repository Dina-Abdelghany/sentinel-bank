package com.dina.banking.service;

import com.dina.banking.dto.request.TransferRequest;
import com.dina.banking.dto.response.PageResponse;
import com.dina.banking.dto.response.TransactionResponse;
import com.dina.banking.dto.response.TransactionResult;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;

public interface TransactionService {

    TransactionResult deposit(String username, String accountNumber, BigDecimal amount, String idempotencyKey);

    /** Fraud-checked. A suspicious withdrawal is stored as BLOCKED and raises FraudDetectedException. */
    TransactionResult withdraw(String username, String accountNumber, BigDecimal amount, String idempotencyKey);

    /** Fraud-checked. A suspicious transfer is stored as BLOCKED and raises FraudDetectedException. */
    TransactionResult transfer(String username, TransferRequest request, String idempotencyKey);

    TransactionResponse get(String username, String reference);

    PageResponse<TransactionResponse> history(String username, String accountNumber, Pageable pageable);

    PageResponse<TransactionResponse> listAll(Pageable pageable);
}
