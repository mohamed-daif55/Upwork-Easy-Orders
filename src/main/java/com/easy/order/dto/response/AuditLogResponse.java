package com.easy.order.dto.response;

import com.easy.order.entity.AuditAction;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.Instant;

public record AuditLogResponse(
        Long id,
        String entityType,
        Long entityId,
        AuditAction action,
        String actorEmail,
        String oldValue,
        String newValue,
        String correlationId,
        String details,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        Instant createdAt
) {
}
