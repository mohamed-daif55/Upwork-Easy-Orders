package com.easy.order.dto.request;

import com.easy.order.entity.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Email String email,
        @NotBlank @Size(min = 8, max = 100) String password,
        Role role
) {
    public CreateUserRequest {
        if (role == null) {
            role = Role.CUSTOMER;
        }
    }
}
