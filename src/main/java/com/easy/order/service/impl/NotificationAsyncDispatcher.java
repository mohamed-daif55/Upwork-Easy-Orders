package com.easy.order.service.impl;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
public class NotificationAsyncDispatcher {

    private final NotificationDeliveryService notificationDeliveryService;

    public NotificationAsyncDispatcher(NotificationDeliveryService notificationDeliveryService) {
        this.notificationDeliveryService = notificationDeliveryService;
    }

    @Async("taskExecutor")
    public void dispatchAsync(Long notificationId) {
        notificationDeliveryService.deliver(notificationId);
    }
}
