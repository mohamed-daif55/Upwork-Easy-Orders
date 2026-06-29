package com.easy.order.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateProductRequest(
        @NotBlank @Size(max = 200) String name,
        @Size(max = 5000) String description,
        @NotBlank @Size(max = 100) String sku,
        @NotNull @Positive BigDecimal price,
        @Size(max = 100) String category,
        @PositiveOrZero Integer initialQuantity
) {
    public CreateProductRequest {
        if (initialQuantity == null) {
            initialQuantity = 0;
        }
    }
}
