package com.easy.order.service.impl;

import com.easy.order.dto.request.CreateUserRequest;
import com.easy.order.dto.request.UpdateUserRequest;
import com.easy.order.dto.response.UserResponse;
import com.easy.order.exception.DuplicateResourceException;
import com.easy.order.exception.ResourceNotFoundException;
import com.easy.order.exception.UnauthorizedAccessException;
import com.easy.order.entity.Role;
import com.easy.order.entity.User;
import com.easy.order.mapper.UserMapper;
import com.easy.order.repository.UserRepository;
import com.easy.order.service.UserService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;

    public UserServiceImpl(UserRepository userRepository, PasswordEncoder passwordEncoder, UserMapper userMapper) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.userMapper = userMapper;
    }

    @Override
    @Transactional
    public UserResponse register(CreateUserRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new DuplicateResourceException("Email already registered: " + request.email());
        }

        User user = new User();
        user.setName(request.name());
        user.setEmail(request.email());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        // Public registration is always CUSTOMER; admins are seeded via AdminBootstrap.
        user.setRole(Role.CUSTOMER);

        User saved = userRepository.save(user);
        return userMapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
        return userMapper.toResponse(user);
    }

    @Override
    @Transactional
    public UserResponse update(Long id, UpdateUserRequest request, String authenticatedEmail) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        User authenticatedUser = userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));

        boolean isOwner = user.getId().equals(authenticatedUser.getId());
        boolean isAdmin = authenticatedUser.getRole() == Role.ADMIN;

        if (!isOwner && !isAdmin) {
            throw new UnauthorizedAccessException("You are not allowed to update this user profile");
        }

        if (request.name() != null && !request.name().isBlank()) {
            user.setName(request.name());
        }

        if (request.email() != null && !request.email().isBlank()) {
            if (!request.email().equals(user.getEmail()) && userRepository.existsByEmail(request.email())) {
                throw new DuplicateResourceException("Email already registered: " + request.email());
            }
            user.setEmail(request.email());
        }

        User updated = userRepository.save(user);
        return userMapper.toResponse(updated);
    }
}
