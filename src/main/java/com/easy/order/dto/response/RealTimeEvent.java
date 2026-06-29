package com.easy.order.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.Instant;

/**
 * The common envelope every SSE message is wrapped in. Giving all events the same
 * outer shape (what kind, when, and the actual data) lets the frontend handle them
 * uniformly. The payload is intentionally Object so any of the type-specific
 * payloads can ride inside it.
 */
public record RealTimeEvent(
        String type,
        // Serialize as an ISO-8601 string instead of a numeric array so it's
        // easy to read and parse on the client.
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        Instant timestamp,
        Object payload
) {
}
