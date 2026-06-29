package com.easy.order.event;

import com.easy.order.entity.NotificationType;

/**
 * Fired right after a notification is persisted. Carries everything the client
 * needs to show it instantly, so the live push doesn't require a follow-up fetch.
 * userId tells the listener which user's notification topic to push to.
 */
public record NotificationQueuedEvent(
        Long notificationId,
        Long userId,
        NotificationType type,
        String subject,
        String message
) {
}
