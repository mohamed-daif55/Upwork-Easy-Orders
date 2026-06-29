package com.easy.order.service;

import com.easy.order.entity.NotificationChannel;

public interface NotificationSender {

    void send(NotificationChannel channel, String recipient, String subject, String message);
}
