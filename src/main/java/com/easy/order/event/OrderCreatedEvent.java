package com.easy.order.event;

public record OrderCreatedEvent(Long orderId, Long userId, String userEmail) {
}
