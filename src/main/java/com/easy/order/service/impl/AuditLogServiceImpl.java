package com.easy.order.service.impl;

import com.easy.order.dto.response.AuditLogResponse;
import com.easy.order.dto.response.PagedResponse;
import com.easy.order.entity.AuditAction;
import com.easy.order.entity.AuditLog;
import com.easy.order.mapper.AuditLogMapper;
import com.easy.order.repository.AuditLogRepository;
import com.easy.order.service.AuditLogService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditLogServiceImpl implements AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final AuditLogMapper auditLogMapper;

    public AuditLogServiceImpl(AuditLogRepository auditLogRepository, AuditLogMapper auditLogMapper) {
        this.auditLogRepository = auditLogRepository;
        this.auditLogMapper = auditLogMapper;
    }

    @Override
    @Transactional
    public void log(String entityType, Long entityId, AuditAction action, String actorEmail,
                    String oldValue, String newValue, String details) {
        log(entityType, entityId, action, actorEmail, oldValue, newValue, details, null);
    }

    @Override
    @Transactional
    public void log(String entityType, Long entityId, AuditAction action, String actorEmail,
                    String oldValue, String newValue, String details, String correlationId) {
        AuditLog entry = new AuditLog();
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setAction(action);
        entry.setActorEmail(actorEmail);
        entry.setOldValue(oldValue);
        entry.setNewValue(newValue);
        entry.setDetails(details);
        entry.setCorrelationId(correlationId);
        auditLogRepository.save(entry);
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<AuditLogResponse> listByEntity(String entityType, Long entityId, Pageable pageable) {
        Page<AuditLogResponse> page = auditLogRepository
                .findByEntityTypeAndEntityId(entityType, entityId, pageable)
                .map(auditLogMapper::toResponse);
        return PagedResponse.from(page);
    }
}
