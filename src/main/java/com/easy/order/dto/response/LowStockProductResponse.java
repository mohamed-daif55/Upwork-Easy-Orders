package com.easy.order.dto.response;

public record LowStockProductResponse(
        Long productId,
        String name,
        String sku,
        int quantity,
        int reservedQuantity,
        int availableQuantity
) {
}
