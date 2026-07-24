package com.easy.order.controller;

import com.easy.order.config.JwtProperties;
import com.easy.order.dto.request.CreateUserRequest;
import com.easy.order.dto.response.UserResponse;
import com.easy.order.exception.GlobalExceptionHandler;
import com.easy.order.entity.Role;
import com.easy.order.security.CustomUserDetailsService;
import com.easy.order.security.JwtService;
import com.easy.order.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = UserController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class UserControllerTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @MockitoBean
    private JwtProperties jwtProperties;

    @Test
    void register_shouldReturn201_whenRequestIsValid() throws Exception {
        CreateUserRequest request = new CreateUserRequest("daif", "daif@example.com", "password123");
        UserResponse response = new UserResponse(1L, "daif", "daif@example.com", Role.CUSTOMER, Instant.now(), Instant.now());

        when(userService.register(any(CreateUserRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.email").value("daif@example.com"));
    }

    @Test
    void register_shouldReturn400_whenValidationFails() throws Exception {
        CreateUserRequest request = new CreateUserRequest("", "not-an-email", "short");

        mockMvc.perform(post("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors").isArray());
    }

    @Test
    void register_shouldAlwaysCreateCustomer_evenIfRoleSentInJson() throws Exception {
        UserResponse response = new UserResponse(2L, "daif", "customer@example.com", Role.CUSTOMER, Instant.now(), Instant.now());
        when(userService.register(any(CreateUserRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"daif","email":"customer@example.com","password":"password123","role":"ADMIN"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("CUSTOMER"));
    }

    @Test
    @WithMockUser(username = "daif@example.com")
    void getById_shouldReturn200_whenUserExists() throws Exception {
        UserResponse response = new UserResponse(1L, "daif", "daif@example.com", Role.CUSTOMER, Instant.now(), Instant.now());
        when(userService.getById(1L)).thenReturn(response);

        mockMvc.perform(get("/api/v1/users/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }
}
