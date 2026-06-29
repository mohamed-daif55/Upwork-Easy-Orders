package com.easy.order.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.Instant;

public record InventoryResponse(
        Long productId,
        int quantity,
        int reservedQuantity,
        int availableQuantity,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        Instant updatedAt
) {
}
