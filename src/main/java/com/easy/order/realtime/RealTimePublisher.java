package com.easy.order.realtime;

import com.easy.order.dto.response.InventoryResponse;
import com.easy.order.dto.response.NotificationPushPayload;
import com.easy.order.dto.response.OrderStatusUpdatePayload;
import com.easy.order.dto.response.RealTimeEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Instant;
import java.util.List;

/**
 * The "broadcaster" side of the feature. Given a payload, it works out which
 * topic it belongs to, serializes it to JSON, and pushes it down every open
 * SSE connection on that topic.
 *
 * <p>Keeping the topic-naming logic here (the {@code *Topic} helpers) means the
 * subscribe side and the publish side always agree on the exact same string,
 * which is the whole reason a subscriber and a publisher ever find each other.
 */
@Service
public class RealTimePublisher {

    private static final Logger log = LoggerFactory.getLogger(RealTimePublisher.class);

    // These show up as the SSE "event:" name on the wire, so the frontend can
    // switch on them (eventSource.addEventListener("ORDER_STATUS", ...)).
    public static final String EVENT_ORDER_STATUS = "ORDER_STATUS";
    public static final String EVENT_INVENTORY = "INVENTORY";
    public static final String EVENT_NOTIFICATION = "NOTIFICATION";
    public static final String EVENT_HEARTBEAT = "HEARTBEAT";

    private final SseEmitterRegistry registry;
    // We build our own mapper instead of injecting one: this bean has to work
    // even in slim test slices that don't wire up the app's ObjectMapper, and
    // findAndRegisterModules() pulls in JavaTimeModule so Instants serialize as
    // ISO strings rather than blowing up.
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    public RealTimePublisher(SseEmitterRegistry registry) {
        this.registry = registry;
    }

    // Topic names are just stable, unique strings per resource. Prefixing by
    // type ("order-status:", "inventory:", ...) keeps the three streams from
    // ever colliding even if their IDs happen to match.
    public static String orderStatusTopic(Long orderId) {
        return "order-status:" + orderId;
    }

    public static String inventoryTopic(Long productId) {
        return "inventory:" + productId;
    }

    public static String notificationsTopic(Long userId) {
        return "notifications:" + userId;
    }

    public void publishOrderStatus(OrderStatusUpdatePayload payload) {
        publish(orderStatusTopic(payload.orderId()), EVENT_ORDER_STATUS, payload);
    }

    public void publishInventory(InventoryResponse payload) {
        publish(inventoryTopic(payload.productId()), EVENT_INVENTORY, payload);
    }

    public void publishNotification(Long userId, NotificationPushPayload payload) {
        publish(notificationsTopic(userId), EVENT_NOTIFICATION, payload);
    }

    // Sent straight after a client connects so it sees the current state right
    // away instead of waiting for the next change. This one is allowed to throw:
    // if we can't even send the first event, the controller should fail the
    // connection rather than hand back a broken stream.
    public void sendInitialEvent(SseEmitter emitter, String eventType, Object payload) throws IOException {
        emitter.send(buildSseEvent(eventType, payload));
    }

    // Periodic "still here" ping to every topic. Without it, proxies and load
    // balancers tend to kill an idle connection that hasn't sent bytes in a while.
    public void publishHeartbeat() {
        for (String topic : registry.topics()) {
            publish(topic, EVENT_HEARTBEAT, "ping");
        }
    }

    private void publish(String topic, String eventType, Object payload) {
        List<SseEmitter> emitters = registry.getEmitters(topic);
        if (emitters.isEmpty()) {
            // Nobody's listening on this topic, so there's nothing to do (and no
            // point paying for JSON serialization).
            return;
        }

        // Serialize once, then fan the same payload out to every subscriber.
        SseEmitter.SseEventBuilder event;
        try {
            event = buildSseEvent(eventType, payload);
        } catch (IOException ex) {
            // A bad payload shouldn't take down the request that triggered this;
            // log it and move on rather than propagating to the event publisher.
            log.warn("Failed to serialize real-time event for topic {}: {}", topic, ex.getMessage());
            return;
        }

        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(event);
            } catch (IOException ex) {
                // The client went away mid-send. Drop it and close it out so we
                // stop trying; the other subscribers on this topic are unaffected.
                registry.remove(topic, emitter);
                emitter.completeWithError(ex);
            }
        }
    }

    // Wraps the payload in a small envelope (type + timestamp + data) so the
    // client always receives a consistent shape regardless of the event.
    private SseEmitter.SseEventBuilder buildSseEvent(String eventType, Object payload) throws IOException {
        RealTimeEvent event = new RealTimeEvent(eventType, Instant.now(), payload);
        try {
            return SseEmitter.event()
                    .name(eventType)
                    .data(objectMapper.writeValueAsString(event));
        } catch (JsonProcessingException ex) {
            throw new IOException("Failed to serialize real-time event", ex);
        }
    }
}
