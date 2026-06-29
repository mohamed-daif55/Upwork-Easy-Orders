package com.easy.order.dto.response;

import com.easy.order.entity.Role;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.Instant;

public record UserResponse(
        Long id,
        String name,
        String email,
        Role role,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        Instant createdAt,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        Instant updatedAt
) {
}
