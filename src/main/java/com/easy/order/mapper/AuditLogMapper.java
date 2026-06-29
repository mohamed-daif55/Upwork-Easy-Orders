package com.easy.order.mapper;

import com.easy.order.dto.response.AuditLogResponse;
import com.easy.order.entity.AuditLog;
import org.springframework.stereotype.Component;

@Component
public class AuditLogMapper {

    public AuditLogResponse toResponse(AuditLog log) {
        return new AuditLogResponse(
                log.getId(),
                log.getEntityType(),
                log.getEntityId(),
                log.getAction(),
                log.getActorEmail(),
                log.getOldValue(),
                log.getNewValue(),
                log.getCorrelationId(),
                log.getDetails(),
                log.getCreatedAt()
        );
    }
}
