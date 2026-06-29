package com.easy.order.integration;

import com.easy.order.dto.request.CreateOrderRequest;
import com.easy.order.dto.request.CreateProductRequest;
import com.easy.order.dto.request.CreateUserRequest;
import com.easy.order.dto.request.LoginRequest;
import com.easy.order.dto.request.OrderItemRequest;
import com.easy.order.entity.Role;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrderIntegrationTest {

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Autowired
    private MockMvc mockMvc;

    private String register(String name, String email, Role role) throws Exception {
        CreateUserRequest request = new CreateUserRequest(name, email, "password123", role);
        mockMvc.perform(post("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        LoginRequest login = new LoginRequest(email, "password123");
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(login)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void placeOrder_reservesStock_thenCancel_releasesStock() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String adminToken = register("Admin", "admin-" + suffix + "@example.com", Role.ADMIN);
        String customerToken = register("Customer", "cust-" + suffix + "@example.com", Role.CUSTOMER);

        CreateProductRequest productRequest = new CreateProductRequest(
                "Order Widget", "For order test", "SKU-ORD-" + suffix,
                new BigDecimal("25.00"), "Electronics", 10
        );
        MvcResult createProduct = mockMvc.perform(post("/api/v1/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(productRequest)))
                .andExpect(status().isCreated())
                .andReturn();
        long productId = objectMapper.readTree(createProduct.getResponse().getContentAsString()).get("id").asLong();

        CreateOrderRequest orderRequest = new CreateOrderRequest(List.of(new OrderItemRequest(productId, 3)));
        MvcResult createOrder = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.totalAmount").value(75.00))
                .andExpect(jsonPath("$.items[0].quantity").value(3))
                .andReturn();
        long orderId = objectMapper.readTree(createOrder.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/v1/orders/{id}", orderId)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(orderId));

        mockMvc.perform(get("/api/v1/orders")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/v1/products/{id}/inventory", productId)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reservedQuantity").value(3))
                .andExpect(jsonPath("$.availableQuantity").value(7));

        mockMvc.perform(put("/api/v1/orders/{id}/cancel", orderId)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        mockMvc.perform(get("/api/v1/products/{id}/inventory", productId)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reservedQuantity").value(0))
                .andExpect(jsonPath("$.availableQuantity").value(10));
    }

    @Test
    void placeOrder_shouldReturn409_whenStockInsufficient() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String adminToken = register("Admin", "admin2-" + suffix + "@example.com", Role.ADMIN);
        String customerToken = register("Customer", "cust2-" + suffix + "@example.com", Role.CUSTOMER);

        CreateProductRequest productRequest = new CreateProductRequest(
                "Scarce Widget", "Low stock", "SKU-LOW-" + suffix,
                new BigDecimal("5.00"), "Electronics", 2
        );
        MvcResult createProduct = mockMvc.perform(post("/api/v1/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(productRequest)))
                .andExpect(status().isCreated())
                .andReturn();
        long productId = objectMapper.readTree(createProduct.getResponse().getContentAsString()).get("id").asLong();

        CreateOrderRequest orderRequest = new CreateOrderRequest(List.of(new OrderItemRequest(productId, 5)));
        mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderRequest)))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/v1/products/{id}/inventory", productId)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reservedQuantity").value(0))
                .andExpect(jsonPath("$.availableQuantity").value(2));
    }
}
