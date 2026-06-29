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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Spy
    private UserMapper userMapper = new UserMapper();

    @InjectMocks
    private UserServiceImpl userService;

    private User existingUser;

    @BeforeEach
    void setUp() {
        existingUser = new User();
        existingUser.setId(1L);
        existingUser.setName("daif");
        existingUser.setEmail("daif@example.com");
        existingUser.setPasswordHash("hashed");
        existingUser.setRole(Role.CUSTOMER);
        existingUser.setCreatedAt(Instant.now());
        existingUser.setUpdatedAt(Instant.now());
    }

    @Test
    void register_shouldCreateUser_whenEmailIsUnique() {
        CreateUserRequest request = new CreateUserRequest("Jane Doe", "jane@example.com", "password123", Role.CUSTOMER);

        when(userRepository.existsByEmail(request.email())).thenReturn(false);
        when(passwordEncoder.encode(request.password())).thenReturn("hashed-password");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(2L);
            user.setCreatedAt(Instant.now());
            user.setUpdatedAt(Instant.now());
            return user;
        });

        UserResponse response = userService.register(request);

        assertThat(response.email()).isEqualTo("jane@example.com");
        assertThat(response.role()).isEqualTo(Role.CUSTOMER);
        verify(userRepository).save(any(User.class));
    }

    @Test
    void register_shouldThrow_whenEmailExists() {
        CreateUserRequest request = new CreateUserRequest("Jane Doe", "daif@example.com", "password123", Role.CUSTOMER);
        when(userRepository.existsByEmail(request.email())).thenReturn(true);

        assertThatThrownBy(() -> userService.register(request))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("daif@example.com");

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void getById_shouldReturnUser_whenFound() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(existingUser));

        UserResponse response = userService.getById(1L);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.email()).isEqualTo("daif@example.com");
    }

    @Test
    void getById_shouldThrow_whenNotFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getById(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void update_shouldUpdateProfile_whenOwner() {
        UpdateUserRequest request = new UpdateUserRequest("Updated Name", null);
        when(userRepository.findById(1L)).thenReturn(Optional.of(existingUser));
        when(userRepository.findByEmail("daif@example.com")).thenReturn(Optional.of(existingUser));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            return user;
        });

        UserResponse response = userService.update(1L, request, "daif@example.com");

        assertThat(response.name()).isEqualTo("Updated Name");
    }

    @Test
    void update_shouldThrow_whenNotOwnerOrAdmin() {
        User otherUser = new User();
        otherUser.setId(2L);
        otherUser.setEmail("other@example.com");
        otherUser.setRole(Role.CUSTOMER);

        when(userRepository.findById(1L)).thenReturn(Optional.of(existingUser));
        when(userRepository.findByEmail("other@example.com")).thenReturn(Optional.of(otherUser));

        assertThatThrownBy(() -> userService.update(1L, new UpdateUserRequest("X", null), "other@example.com"))
                .isInstanceOf(UnauthorizedAccessException.class);

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void update_shouldAllowAdmin_toUpdateOtherUser() {
        User admin = new User();
        admin.setId(2L);
        admin.setEmail("admin@example.com");
        admin.setRole(Role.ADMIN);

        when(userRepository.findById(1L)).thenReturn(Optional.of(existingUser));
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(admin));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse response = userService.update(1L, new UpdateUserRequest("Admin Updated", null), "admin@example.com");

        assertThat(response.name()).isEqualTo("Admin Updated");
    }
}
