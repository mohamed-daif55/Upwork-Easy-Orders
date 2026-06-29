package com.easy.order.event;

import com.easy.order.entity.OrderStatus;

public record OrderStatusChangedEvent(
        Long orderId,
        Long userId,
        String userEmail,
        OrderStatus oldStatus,
        OrderStatus newStatus
) {
}
