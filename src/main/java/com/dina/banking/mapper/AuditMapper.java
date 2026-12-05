package com.dina.banking.mapper;

import com.dina.banking.dto.response.AuditLogResponse;
import com.dina.banking.model.AuditLog;
import org.mapstruct.Mapper;

@Mapper
public interface AuditMapper {

    AuditLogResponse toResponse(AuditLog log);
}
