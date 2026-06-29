package com.easy.order.dto.response;

import com.easy.order.entity.NotificationChannel;
import com.easy.order.entity.NotificationStatus;
import com.easy.order.entity.NotificationType;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.Instant;

public record NotificationResponse(
        Long id,
        NotificationType type,
        NotificationChannel channel,
        NotificationStatus status,
        String recipient,
        String subject,
        String message,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        Instant createdAt,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        Instant sentAt
) {
}
