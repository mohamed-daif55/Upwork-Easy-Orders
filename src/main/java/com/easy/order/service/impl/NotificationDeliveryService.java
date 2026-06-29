package com.easy.order.service.impl;

import com.easy.order.entity.Notification;
import com.easy.order.entity.NotificationStatus;
import com.easy.order.repository.NotificationRepository;
import com.easy.order.service.NotificationSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class NotificationDeliveryService {

    private final NotificationRepository notificationRepository;
    private final NotificationSender notificationSender;

    public NotificationDeliveryService(
            NotificationRepository notificationRepository,
            NotificationSender notificationSender
    ) {
        this.notificationRepository = notificationRepository;
        this.notificationSender = notificationSender;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void deliver(Long notificationId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new IllegalStateException("Notification not found: " + notificationId));

        if (notification.getStatus() != NotificationStatus.PENDING) {
            return;
        }

        try {
            notificationSender.send(
                    notification.getChannel(),
                    notification.getRecipient(),
                    notification.getSubject(),
                    notification.getMessage()
            );
            notification.setStatus(NotificationStatus.SENT);
            notification.setSentAt(Instant.now());
        } catch (Exception ex) {
            notification.setStatus(NotificationStatus.FAILED);
        }
        notificationRepository.save(notification);
    }
}
