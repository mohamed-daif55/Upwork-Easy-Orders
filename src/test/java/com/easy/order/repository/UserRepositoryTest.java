package com.easy.order.repository;

import com.easy.order.entity.Role;
import com.easy.order.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @Test
    void findByEmail_shouldReturnUser_whenExists() {
        User user = new User();
        user.setName("Test User");
        user.setEmail("test@example.com");
        user.setPasswordHash("hash");
        user.setRole(Role.CUSTOMER);
        userRepository.save(user);

        assertThat(userRepository.findByEmail("test@example.com")).isPresent();
        assertThat(userRepository.existsByEmail("test@example.com")).isTrue();
    }

    @Test
    void findByEmail_shouldReturnEmpty_whenNotExists() {
        assertThat(userRepository.findByEmail("missing@example.com")).isEmpty();
    }
}
