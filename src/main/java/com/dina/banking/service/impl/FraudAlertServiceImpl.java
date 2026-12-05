package com.dina.banking.service.impl;

import com.dina.banking.dto.request.ReviewRequest;
import com.dina.banking.dto.response.FraudAlertResponse;
import com.dina.banking.dto.response.PageResponse;
import com.dina.banking.exception.NotFoundException;
import com.dina.banking.fraud.FraudSignal;
import com.dina.banking.mapper.FraudAlertMapper;
import com.dina.banking.model.AlertStatus;
import com.dina.banking.model.AuditAction;
import com.dina.banking.model.FraudAlert;
import com.dina.banking.model.ReviewDecision;
import com.dina.banking.model.Transaction;
import com.dina.banking.repository.FraudAlertRepository;
import com.dina.banking.service.AccountService;
import com.dina.banking.service.AuditService;
import com.dina.banking.service.FraudAlertService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

/**
 * Fraud alert lifecycle: OPEN when a transaction is blocked, then CONFIRMED or DISMISSED
 * by an admin. Confirming freezes the source account.
 */
@Service
@RequiredArgsConstructor
public class FraudAlertServiceImpl implements FraudAlertService {

    private final FraudAlertRepository repository;
    private final FraudAlertMapper mapper;
    private final AccountService accountService;
    private final AuditService auditService;
    private final Clock clock;

    /** Called inside the blocked transaction's database transaction. */
    @Override
    @Transactional
    public FraudAlert raise(Transaction blockedTransaction, List<FraudSignal> signals) {
        return repository.save(new FraudAlert(blockedTransaction, signals, clock.instant()));
    }

    /** Rule codes behind a blocked transaction, used when a client retries it with the same key. */
    @Override
    @Transactional(readOnly = true)
    public List<String> rulesFor(Transaction blockedTransaction) {
        return repository.findByTransactionReference(blockedTransaction.getReference())
                .map(FraudAlert::ruleCodeList)
                .orElse(List.of());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<FraudAlertResponse> search(AlertStatus status, Pageable pageable) {
        var page = status == null ? repository.findAll(pageable) : repository.findByStatus(status, pageable);
        return PageResponse.from(page.map(mapper::toResponse));
    }

    /**
     * Confirming an alert freezes the source account in the same database transaction,
     * so there is no moment where fraud is confirmed but the account can still move money.
     */
    @Override
    @Transactional
    public FraudAlertResponse review(Long alertId, ReviewRequest request, String reviewer) {
        FraudAlert alert = repository.findById(alertId)
                .orElseThrow(() -> new NotFoundException("FraudAlert", String.valueOf(alertId)));
        alert.review(request.decision(), reviewer, request.note(), clock.instant()); // throws 409 if already reviewed

        String reference = alert.getTransaction().getReference();
        if (request.decision() == ReviewDecision.CONFIRM) {
            auditService.record(AuditAction.FRAUD_ALERT_CONFIRMED, reviewer, reference, request.note());
            var source = alert.getTransaction().getSourceAccount();
            // Skip if an admin already froze it manually; freezing twice would be an error.
            if (source != null && source.isActive()) {
                accountService.freeze(reviewer, source.getAccountNumber());
            }
        } else {
            auditService.record(AuditAction.FRAUD_ALERT_DISMISSED, reviewer, reference, request.note());
        }
        return mapper.toResponse(alert);
    }
}
