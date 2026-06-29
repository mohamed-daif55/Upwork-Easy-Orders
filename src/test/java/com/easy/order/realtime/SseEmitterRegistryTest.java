package com.easy.order.realtime;

import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import static org.assertj.core.api.Assertions.assertThat;

class SseEmitterRegistryTest {

    private final SseEmitterRegistry registry = new SseEmitterRegistry();

    @Test
    void subscribe_shouldRegisterEmitterForTopic() {
        SseEmitter emitter = registry.subscribe("inventory:1");

        assertThat(registry.getEmitters("inventory:1")).containsExactly(emitter);
    }

    @Test
    void remove_shouldUnregisterEmitter() {
        SseEmitter emitter = registry.subscribe("order-status:5");
        registry.remove("order-status:5", emitter);

        assertThat(registry.getEmitters("order-status:5")).isEmpty();
    }
}
