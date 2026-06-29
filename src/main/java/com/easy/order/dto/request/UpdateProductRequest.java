package com.easy.order.dto.request;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record UpdateProductRequest(
        @Size(max = 200) String name,
        @Size(max = 5000) String description,
        @Positive BigDecimal price,
        @Size(max = 100) String category,
        Boolean active
) {
}
