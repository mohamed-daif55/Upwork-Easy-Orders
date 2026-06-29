package com.easy.order.dto.request;

import com.easy.order.entity.PaymentMethod;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreatePaymentRequest(
        @NotBlank @Size(max = 100) String idempotencyKey,
        @NotNull PaymentMethod paymentMethod
) {
}
