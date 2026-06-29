package com.easy.order.service;

import com.easy.order.dto.response.NotificationResponse;
import com.easy.order.dto.response.PagedResponse;
import com.easy.order.entity.NotificationChannel;
import com.easy.order.entity.NotificationType;
import org.springframework.data.domain.Pageable;

public interface NotificationService {

    void queue(Long userId, String recipient, NotificationType type,
               NotificationChannel channel, String subject, String message);

    PagedResponse<NotificationResponse> listForUser(Long userId, Pageable pageable);
}
