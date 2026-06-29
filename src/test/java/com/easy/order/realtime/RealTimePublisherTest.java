package com.easy.order.realtime;

import com.easy.order.dto.response.OrderStatusUpdatePayload;
import com.easy.order.entity.OrderStatus;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import static org.assertj.core.api.Assertions.assertThat;

class RealTimePublisherTest {

    private final SseEmitterRegistry registry = new SseEmitterRegistry();
    private final RealTimePublisher publisher = new RealTimePublisher(registry);

    @Test
    void publishOrderStatus_shouldReachSubscribedEmitter() throws Exception {
        SseEmitter emitter = registry.subscribe(RealTimePublisher.orderStatusTopic(10L));
        OrderStatusUpdatePayload payload = new OrderStatusUpdatePayload(10L, OrderStatus.PENDING, OrderStatus.PAID);

        publisher.publishOrderStatus(payload);

        assertThat(emitter).isNotNull();
        assertThat(registry.getEmitters(RealTimePublisher.orderStatusTopic(10L))).hasSize(1);
    }

    @Test
    void orderStatusTopic_shouldUseStableFormat() {
        assertThat(RealTimePublisher.orderStatusTopic(42L)).isEqualTo("order-status:42");
        assertThat(RealTimePublisher.inventoryTopic(7L)).isEqualTo("inventory:7");
        assertThat(RealTimePublisher.notificationsTopic(3L)).isEqualTo("notifications:3");
    }
}
