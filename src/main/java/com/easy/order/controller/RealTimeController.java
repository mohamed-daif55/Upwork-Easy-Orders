package com.easy.order.controller;

import com.easy.order.realtime.RealTimeSubscriptionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;

/**
 * HTTP entry points for the live streams. Each endpoint returns an SseEmitter
 * and produces text/event-stream, which is what tells the browser/client to hold
 * the connection open and treat the response as Server-Sent Events.
 *
 * <p>The controller stays deliberately thin: it only pulls the caller's identity
 * off the security context and delegates the real work (auth + registration) to
 * the subscription service.
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Real-time", description = "Server-Sent Events for live order status, inventory, and notifications")
public class RealTimeController {

    private final RealTimeSubscriptionService subscriptionService;

    public RealTimeController(RealTimeSubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    @GetMapping(value = "/orders/{id}/status/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(
            summary = "Live order status stream (SSE)",
            description = "Pushes order status changes as they happen. Send the current status immediately on connect.",
            security = @SecurityRequirement(name = "bearerAuth")
    )
    public SseEmitter streamOrderStatus(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails principal
    ) throws IOException {
        return subscriptionService.subscribeToOrderStatus(id, principal.getUsername());
    }

    @GetMapping(value = "/products/{id}/inventory/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(
            summary = "Live inventory stream (SSE)",
            description = "Pushes inventory updates when stock is reserved, released, or fulfilled.",
            security = @SecurityRequirement(name = "bearerAuth")
    )
    public SseEmitter streamInventory(@PathVariable Long id) throws IOException {
        return subscriptionService.subscribeToInventory(id);
    }

    @GetMapping(value = "/notifications/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(
            summary = "Live notification stream (SSE)",
            description = "Pushes notifications to the authenticated user as they are created.",
            security = @SecurityRequirement(name = "bearerAuth")
    )
    public SseEmitter streamNotifications(@AuthenticationPrincipal UserDetails principal) throws IOException {
        return subscriptionService.subscribeToNotifications(principal.getUsername());
    }
}
