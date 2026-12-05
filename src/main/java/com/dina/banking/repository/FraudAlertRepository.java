package com.dina.banking.repository;

import com.dina.banking.model.AlertStatus;
import com.dina.banking.model.FraudAlert;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FraudAlertRepository extends JpaRepository<FraudAlert, Long> {

    Page<FraudAlert> findByStatus(AlertStatus status, Pageable pageable);

    Optional<FraudAlert> findByTransactionReference(String reference);
}
