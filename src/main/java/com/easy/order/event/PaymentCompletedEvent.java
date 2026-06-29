package com.easy.order.event;

public record PaymentCompletedEvent(Long paymentId, Long orderId, Long userId, String userEmail, String transactionRef) {
}
