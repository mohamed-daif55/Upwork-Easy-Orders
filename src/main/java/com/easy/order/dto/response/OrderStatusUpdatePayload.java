package com.easy.order.dto.response;

import com.easy.order.entity.OrderStatus;

/**
 * Live order-status payload. oldStatus is null for the initial snapshot sent on
 * connect (there's no transition yet) and otherwise holds the status we moved
 * away from, so the UI can show "PENDING -> PAID" style changes.
 */
public record OrderStatusUpdatePayload(
        Long orderId,
        OrderStatus oldStatus,
        OrderStatus newStatus
) {
}
