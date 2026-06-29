package com.easy.order.dto.response;

import com.easy.order.entity.OrderStatus;

public record OrderStatusResponse(
        Long orderId,
        OrderStatus status
) {
}
