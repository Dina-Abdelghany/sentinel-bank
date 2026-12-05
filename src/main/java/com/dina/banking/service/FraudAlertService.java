package com.dina.banking.service;

import com.dina.banking.dto.request.ReviewRequest;
import com.dina.banking.dto.response.FraudAlertResponse;
import com.dina.banking.dto.response.PageResponse;
import com.dina.banking.fraud.FraudSignal;
import com.dina.banking.model.AlertStatus;
import com.dina.banking.model.FraudAlert;
import com.dina.banking.model.Transaction;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface FraudAlertService {

    /** Opens an alert for a blocked transaction, inside the same database transaction. */
    FraudAlert raise(Transaction blockedTransaction, List<FraudSignal> signals);

    /** Rule codes behind a blocked transaction, used when a client retries it with the same key. */
    List<String> rulesFor(Transaction blockedTransaction);

    PageResponse<FraudAlertResponse> search(AlertStatus status, Pageable pageable);

    /** CONFIRM freezes the source account; DISMISS closes the alert as a false positive. */
    FraudAlertResponse review(Long alertId, ReviewRequest request, String reviewer);
}
