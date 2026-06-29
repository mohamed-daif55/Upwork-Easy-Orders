package com.easy.order.mapper;

import com.easy.order.dto.response.NotificationResponse;
import com.easy.order.entity.Notification;
import org.springframework.stereotype.Component;

@Component
public class NotificationMapper {

    public NotificationResponse toResponse(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getType(),
                notification.getChannel(),
                notification.getStatus(),
                notification.getRecipient(),
                notification.getSubject(),
                notification.getMessage(),
                notification.getCreatedAt(),
                notification.getSentAt()
        );
    }
}
