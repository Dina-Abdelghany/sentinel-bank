package com.dina.banking.service;

import com.dina.banking.dto.response.AuditLogResponse;
import com.dina.banking.dto.response.PageResponse;
import com.dina.banking.model.AuditAction;
import org.springframework.data.domain.Pageable;

public interface AuditService {

    /** Appends an entry in the caller's transaction, so it is kept only if the business change is kept. */
    void record(AuditAction action, String actor, String targetRef, String details);

    PageResponse<AuditLogResponse> search(AuditAction action, Pageable pageable);
}
