package com.easy.order.service;

import com.easy.order.dto.response.AuditLogResponse;
import com.easy.order.dto.response.PagedResponse;
import com.easy.order.entity.AuditAction;
import org.springframework.data.domain.Pageable;

public interface AuditLogService {

    void log(String entityType, Long entityId, AuditAction action, String actorEmail,
             String oldValue, String newValue, String details);

    void log(String entityType, Long entityId, AuditAction action, String actorEmail,
             String oldValue, String newValue, String details, String correlationId);

    PagedResponse<AuditLogResponse> listByEntity(String entityType, Long entityId, Pageable pageable);
}
