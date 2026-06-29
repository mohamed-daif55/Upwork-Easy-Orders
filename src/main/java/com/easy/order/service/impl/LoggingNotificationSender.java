package com.easy.order.service.impl;

import com.easy.order.entity.NotificationChannel;
import com.easy.order.service.NotificationSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class LoggingNotificationSender implements NotificationSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingNotificationSender.class);

    @Override
    public void send(NotificationChannel channel, String recipient, String subject, String message) {
        log.info("[{}] to={} subject={} body={}", channel, recipient, subject, message);
    }
}
