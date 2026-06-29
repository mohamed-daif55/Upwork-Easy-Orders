package com.easy.order.event;

public record PaymentFailedEvent(Long paymentId, Long orderId, Long userId, String userEmail, String reason) {
}
