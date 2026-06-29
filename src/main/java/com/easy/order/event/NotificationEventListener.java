package com.easy.order.event;

import com.easy.order.entity.NotificationChannel;
import com.easy.order.entity.NotificationType;
import com.easy.order.service.NotificationService;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
public class NotificationEventListener {

    private final NotificationService notificationService;

    public NotificationEventListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Async("taskExecutor")
    @EventListener
    public void onOrderCreated(OrderCreatedEvent event) {
        notificationService.queue(
                event.userId(),
                event.userEmail(),
                NotificationType.ORDER_PLACED,
                NotificationChannel.EMAIL,
                "Order placed",
                "Your order #" + event.orderId() + " has been placed and is pending payment."
        );
    }

    @Async("taskExecutor")
    @EventListener
    public void onOrderStatusChanged(OrderStatusChangedEvent event) {
        notificationService.queue(
                event.userId(),
                event.userEmail(),
                NotificationType.ORDER_STATUS_CHANGED,
                NotificationChannel.EMAIL,
                "Order status updated",
                "Order #" + event.orderId() + " changed from " + event.oldStatus() + " to " + event.newStatus() + "."
        );
    }

    @Async("taskExecutor")
    @EventListener
    public void onPaymentCompleted(PaymentCompletedEvent event) {
        notificationService.queue(
                event.userId(),
                event.userEmail(),
                NotificationType.PAYMENT_SUCCESS,
                NotificationChannel.EMAIL,
                "Payment successful",
                "Payment for order #" + event.orderId() + " completed. Reference: " + event.transactionRef()
        );
        notificationService.queue(
                event.userId(),
                event.userEmail(),
                NotificationType.PAYMENT_SUCCESS,
                NotificationChannel.SMS,
                null,
                "Payment for order #" + event.orderId() + " was successful."
        );
    }

    @Async("taskExecutor")
    @EventListener
    public void onPaymentFailed(PaymentFailedEvent event) {
        notificationService.queue(
                event.userId(),
                event.userEmail(),
                NotificationType.PAYMENT_FAILED,
                NotificationChannel.EMAIL,
                "Payment failed",
                "Payment for order #" + event.orderId() + " failed: " + event.reason()
        );
    }
}
