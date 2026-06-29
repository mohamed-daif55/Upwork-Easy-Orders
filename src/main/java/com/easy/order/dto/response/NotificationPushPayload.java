package com.easy.order.dto.response;

import com.easy.order.entity.NotificationType;

/**
 * The shape of a notification as pushed over SSE — just enough for the client to
 * render a toast/badge without calling back to the notifications endpoint.
 */
public record NotificationPushPayload(
        Long notificationId,
        NotificationType type,
        String subject,
        String message
) {
}
