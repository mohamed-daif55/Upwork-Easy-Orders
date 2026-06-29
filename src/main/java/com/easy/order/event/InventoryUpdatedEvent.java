package com.easy.order.event;

/**
 * Fired whenever stock changes (reserve/release/fulfill). The real-time listener
 * turns this into a live inventory push; it carries the post-change numbers so
 * subscribers don't have to hit the DB again.
 */
public record InventoryUpdatedEvent(
        Long productId,
        int quantity,
        int reservedQuantity,
        int availableQuantity
) {
}
