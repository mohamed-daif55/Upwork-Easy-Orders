package com.easy.order.realtime;

import com.easy.order.dto.response.InventoryResponse;
import com.easy.order.dto.response.NotificationPushPayload;
import com.easy.order.dto.response.OrderStatusUpdatePayload;
import com.easy.order.entity.OrderStatus;
import com.easy.order.event.InventoryUpdatedEvent;
import com.easy.order.event.NotificationQueuedEvent;
import com.easy.order.event.OrderCreatedEvent;
import com.easy.order.event.OrderStatusChangedEvent;
import com.easy.order.event.PaymentCompletedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * The bridge between the domain and the live streams. The rest of the app just
 * fires its normal domain events; this listener translates each one into the
 * matching SSE payload and hands it to the publisher.
 *
 * <p>Every handler is {@code @Async} so pushing to clients never slows down (or
 * fails) the business operation that fired the event — a stuck subscriber must
 * not be able to hold up order creation or payment.
 */
@Component
public class RealTimeEventListener {

    private final RealTimePublisher publisher;

    public RealTimeEventListener(RealTimePublisher publisher) {
        this.publisher = publisher;
    }

    @Async("taskExecutor")
    @EventListener
    public void onOrderCreated(OrderCreatedEvent event) {
        // A brand new order is always PENDING; there's no previous status yet.
        publisher.publishOrderStatus(new OrderStatusUpdatePayload(
                event.orderId(), null, OrderStatus.PENDING
        ));
    }

    @Async("taskExecutor")
    @EventListener
    public void onOrderStatusChanged(OrderStatusChangedEvent event) {
        publisher.publishOrderStatus(new OrderStatusUpdatePayload(
                event.orderId(), event.oldStatus(), event.newStatus()
        ));
    }

    @Async("taskExecutor")
    @EventListener
    public void onPaymentCompleted(PaymentCompletedEvent event) {
        // A completed payment moves the order PENDING -> PAID, so surface that
        // as a status update too without needing a separate status event.
        publisher.publishOrderStatus(new OrderStatusUpdatePayload(
                event.orderId(), OrderStatus.PENDING, OrderStatus.PAID
        ));
    }

    @Async("taskExecutor")
    @EventListener
    public void onInventoryUpdated(InventoryUpdatedEvent event) {
        // null timestamp: the live event carries the numbers; "last updated" is
        // only meaningful for the persisted read model, not this push.
        publisher.publishInventory(new InventoryResponse(
                event.productId(),
                event.quantity(),
                event.reservedQuantity(),
                event.availableQuantity(),
                null
        ));
    }

    @Async("taskExecutor")
    @EventListener
    public void onNotificationQueued(NotificationQueuedEvent event) {
        publisher.publishNotification(event.userId(), new NotificationPushPayload(
                event.notificationId(),
                event.type(),
                event.subject(),
                event.message()
        ));
    }
}
