package com.dina.banking.repository;

import com.dina.banking.model.AuditAction;
import com.dina.banking.model.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    Page<AuditLog> findByAction(AuditAction action, Pageable pageable);
}
