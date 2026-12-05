package com.dina.banking.service.impl;

import com.dina.banking.dto.response.AuditLogResponse;
import com.dina.banking.dto.response.PageResponse;
import com.dina.banking.mapper.AuditMapper;
import com.dina.banking.model.AuditAction;
import com.dina.banking.model.AuditLog;
import com.dina.banking.repository.AuditLogRepository;
import com.dina.banking.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/**
 * Writes and searches audit entries.
 * <p>
 * {@link #record} has default propagation, so it joins the caller's transaction: an audit row
 * is committed exactly when the business change it describes is committed.
 */
@Service
@RequiredArgsConstructor
public class AuditServiceImpl implements AuditService {

    private final AuditLogRepository repository;
    private final AuditMapper mapper;
    private final Clock clock;

    /** Joins the caller's transaction, so an entry is only kept if the business change is kept. */
    @Override
    @Transactional
    public void record(AuditAction action, String actor, String targetRef, String details) {
        repository.save(new AuditLog(action, actor, targetRef, details, clock.instant()));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> search(AuditAction action, Pageable pageable) {
        var page = action == null ? repository.findAll(pageable) : repository.findByAction(action, pageable);
        return PageResponse.from(page.map(mapper::toResponse));
    }
}
