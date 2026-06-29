package com.easy.order.realtime;

import com.easy.order.dto.response.NotificationPushPayload;
import com.easy.order.dto.response.OrderStatusUpdatePayload;
import com.easy.order.entity.NotificationType;
import com.easy.order.entity.OrderStatus;
import com.easy.order.event.InventoryUpdatedEvent;
import com.easy.order.event.NotificationQueuedEvent;
import com.easy.order.event.OrderCreatedEvent;
import com.easy.order.event.OrderStatusChangedEvent;
import com.easy.order.event.PaymentCompletedEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RealTimeEventListenerTest {

    @Mock
    private RealTimePublisher publisher;

    @InjectMocks
    private RealTimeEventListener listener;

    @Test
    void onOrderCreated_shouldPublishPendingStatus() {
        listener.onOrderCreated(new OrderCreatedEvent(1L, 2L, "user@example.com"));

        ArgumentCaptor<OrderStatusUpdatePayload> captor = ArgumentCaptor.forClass(OrderStatusUpdatePayload.class);
        verify(publisher).publishOrderStatus(captor.capture());
        assertPayload(captor.getValue(), 1L, null, OrderStatus.PENDING);
    }

    @Test
    void onOrderStatusChanged_shouldPublishTransition() {
        listener.onOrderStatusChanged(new OrderStatusChangedEvent(
                1L, 2L, "user@example.com", OrderStatus.PAID, OrderStatus.FULFILLED
        ));

        ArgumentCaptor<OrderStatusUpdatePayload> captor = ArgumentCaptor.forClass(OrderStatusUpdatePayload.class);
        verify(publisher).publishOrderStatus(captor.capture());
        assertPayload(captor.getValue(), 1L, OrderStatus.PAID, OrderStatus.FULFILLED);
    }

    @Test
    void onPaymentCompleted_shouldPublishPaidStatus() {
        listener.onPaymentCompleted(new PaymentCompletedEvent(9L, 1L, 2L, "user@example.com", "txn-1"));

        ArgumentCaptor<OrderStatusUpdatePayload> captor = ArgumentCaptor.forClass(OrderStatusUpdatePayload.class);
        verify(publisher).publishOrderStatus(captor.capture());
        assertPayload(captor.getValue(), 1L, OrderStatus.PENDING, OrderStatus.PAID);
    }

    @Test
    void onInventoryUpdated_shouldPublishInventory() {
        listener.onInventoryUpdated(new InventoryUpdatedEvent(5L, 100, 10, 90));

        verify(publisher).publishInventory(any());
    }

    @Test
    void onNotificationQueued_shouldPublishNotification() {
        listener.onNotificationQueued(new NotificationQueuedEvent(
                11L, 2L, NotificationType.ORDER_PLACED, "Order placed", "Your order is pending"
        ));

        verify(publisher).publishNotification(eq(2L), any(NotificationPushPayload.class));
    }

    private void assertPayload(
            OrderStatusUpdatePayload payload,
            Long orderId,
            OrderStatus oldStatus,
            OrderStatus newStatus
    ) {
        org.assertj.core.api.Assertions.assertThat(payload.orderId()).isEqualTo(orderId);
        org.assertj.core.api.Assertions.assertThat(payload.oldStatus()).isEqualTo(oldStatus);
        org.assertj.core.api.Assertions.assertThat(payload.newStatus()).isEqualTo(newStatus);
    }
}
