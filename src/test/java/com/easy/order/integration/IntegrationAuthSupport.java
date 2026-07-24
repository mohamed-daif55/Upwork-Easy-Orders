package com.easy.order.integration;

import com.easy.order.dto.request.CreateUserRequest;
import com.easy.order.dto.request.LoginRequest;
import com.easy.order.entity.Role;
import com.easy.order.entity.User;
import com.easy.order.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Helpers for integration tests. Admins cannot be created via public registration.
 */
final class IntegrationAuthSupport {

    private IntegrationAuthSupport() {
    }

    static void saveAdmin(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            String name,
            String email,
            String password
    ) {
        User admin = new User();
        admin.setName(name);
        admin.setEmail(email);
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setRole(Role.ADMIN);
        userRepository.save(admin);
    }

    static String registerCustomer(MockMvc mockMvc, ObjectMapper objectMapper, String name, String email)
            throws Exception {
        CreateUserRequest request = new CreateUserRequest(name, email, "password123");
        mockMvc.perform(post("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());
        return login(mockMvc, objectMapper, email, "password123");
    }

    static String loginAdmin(
            MockMvc mockMvc,
            ObjectMapper objectMapper,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            String name,
            String email
    ) throws Exception {
        saveAdmin(userRepository, passwordEncoder, name, email, "password123");
        return login(mockMvc, objectMapper, email, "password123");
    }

    static String login(MockMvc mockMvc, ObjectMapper objectMapper, String email, String password)
            throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(email, password))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }
}
