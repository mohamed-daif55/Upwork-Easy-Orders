package com.easy.order.service.impl;

import com.easy.order.dto.response.NotificationResponse;
import com.easy.order.dto.response.PagedResponse;
import com.easy.order.entity.Notification;
import com.easy.order.entity.NotificationChannel;
import com.easy.order.entity.NotificationStatus;
import com.easy.order.entity.NotificationType;
import com.easy.order.entity.User;
import com.easy.order.event.DomainEventPublisher;
import com.easy.order.event.NotificationQueuedEvent;
import com.easy.order.mapper.NotificationMapper;
import com.easy.order.repository.NotificationRepository;
import com.easy.order.repository.UserRepository;
import com.easy.order.service.NotificationSender;
import com.easy.order.service.NotificationService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
@Service
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final NotificationSender notificationSender;
    private final NotificationMapper notificationMapper;
    private final DomainEventPublisher domainEventPublisher;

    public NotificationServiceImpl(
            NotificationRepository notificationRepository,
            UserRepository userRepository,
            NotificationSender notificationSender,
            NotificationMapper notificationMapper,
            DomainEventPublisher domainEventPublisher
    ) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.notificationSender = notificationSender;
        this.notificationMapper = notificationMapper;
        this.domainEventPublisher = domainEventPublisher;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void queue(Long userId, String recipient, NotificationType type,
                      NotificationChannel channel, String subject, String message) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalStateException("User not found: " + userId));

        Notification notification = new Notification();
        notification.setUser(user);
        notification.setType(type);
        notification.setChannel(channel);
        notification.setRecipient(recipient);
        notification.setSubject(subject);
        notification.setMessage(message);
        notification.setStatus(NotificationStatus.PENDING);

        try {
            notificationSender.send(channel, recipient, subject, message);
            notification.setStatus(NotificationStatus.SENT);
            notification.setSentAt(Instant.now());
        } catch (Exception ex) {
            notification.setStatus(NotificationStatus.FAILED);
        }

        notificationRepository.save(notification);

        domainEventPublisher.publishAfterCommit(new NotificationQueuedEvent(
                notification.getId(),
                userId,
                type,
                subject,
                message
        ));
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<NotificationResponse> listForUser(Long userId, Pageable pageable) {
        Page<NotificationResponse> page = notificationRepository.findByUserId(userId, pageable)
                .map(notificationMapper::toResponse);
        return PagedResponse.from(page);
    }
}
