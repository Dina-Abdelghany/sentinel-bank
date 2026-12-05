package com.dina.banking.dto.response;

import com.dina.banking.model.AuditAction;

import java.time.Instant;

public record AuditLogResponse(Long id, AuditAction action, String actor, String targetRef, String details,
                               Instant createdAt) {
}
