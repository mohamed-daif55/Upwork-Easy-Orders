package com.easy.order.service;

import com.easy.order.dto.request.CreateUserRequest;
import com.easy.order.dto.request.UpdateUserRequest;
import com.easy.order.dto.response.UserResponse;

public interface UserService {

    UserResponse register(CreateUserRequest request);

    UserResponse getById(Long id);

    UserResponse update(Long id, UpdateUserRequest request, String authenticatedEmail);
}
