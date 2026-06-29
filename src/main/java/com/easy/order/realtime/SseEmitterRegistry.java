package com.easy.order.realtime;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Keeps track of every open SSE connection, grouped by "topic" (e.g. a single
 * order, product, or user). This is the in-memory phone book the publisher uses
 * to find who to push an event to.
 *
 * <p>Everything here has to be thread-safe: HTTP request threads add/remove
 * emitters while background event threads iterate over them at the same time.
 */
@Component
public class SseEmitterRegistry {

    // Browsers reconnect on their own, so we don't keep a stream open forever.
    // 30 minutes is a balance between not dropping active clients and not leaking
    // emitters for tabs that quietly went away.
    static final long SSE_TIMEOUT_MS = 30 * 60 * 1000L;

    // One bucket of emitters per topic. ConcurrentHashMap guards the map itself,
    // and CopyOnWriteArrayList lets us iterate a topic's emitters while another
    // thread is adding or removing one without a ConcurrentModificationException.
    private final ConcurrentHashMap<String, CopyOnWriteArrayList<SseEmitter>> emittersByTopic = new ConcurrentHashMap<>();

    public SseEmitter subscribe(String topic) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        emittersByTopic.computeIfAbsent(topic, key -> new CopyOnWriteArrayList<>()).add(emitter);

        // Whichever way the connection ends, drop it from the registry so we
        // don't keep trying to push to a dead client.
        Runnable cleanup = () -> remove(topic, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(error -> cleanup.run());

        return emitter;
    }

    public List<SseEmitter> getEmitters(String topic) {
        CopyOnWriteArrayList<SseEmitter> emitters = emittersByTopic.get(topic);
        // Hand back an immutable snapshot so callers can loop safely and never
        // accidentally mutate our internal list.
        return emitters == null ? List.of() : List.copyOf(emitters);
    }

    public void remove(String topic, SseEmitter emitter) {
        CopyOnWriteArrayList<SseEmitter> emitters = emittersByTopic.get(topic);
        if (emitters != null) {
            emitters.remove(emitter);
            // Tidy up empty topics so the map doesn't grow unbounded over time.
            // The two-arg remove only deletes if the value is still this exact
            // (now-empty) list, avoiding a race with a concurrent subscribe().
            if (emitters.isEmpty()) {
                emittersByTopic.remove(topic, emitters);
            }
        }
    }

    public Iterable<String> topics() {
        return emittersByTopic.keySet();
    }
}
