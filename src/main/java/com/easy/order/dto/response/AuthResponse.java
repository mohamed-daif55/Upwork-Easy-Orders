package com.easy.order.dto.response;

public record AuthResponse(
        String token,
        String type
) {
    public static AuthResponse of(String token) {
        return new AuthResponse(token, "Bearer");
    }
}
