package com.easy.order.realtime;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Sends a tiny "ping" to every open stream on a fixed schedule. This keeps the
 * connections warm so proxies/load balancers don't drop them for being idle, and
 * it surfaces dead clients early (a failed send gets them cleaned up by the
 * publisher). Requires @EnableScheduling, which is turned on in AsyncConfig.
 */
@Component
public class SseHeartbeatScheduler {

    private final RealTimePublisher publisher;

    public SseHeartbeatScheduler(RealTimePublisher publisher) {
        this.publisher = publisher;
    }

    // Every 30s, comfortably under common idle-connection timeouts.
    @Scheduled(fixedRate = 30_000)
    public void sendHeartbeats() {
        publisher.publishHeartbeat();
    }
}
