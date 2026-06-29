package com.easy.order.integration;

import com.easy.order.dto.request.CreateOrderRequest;
import com.easy.order.dto.request.CreatePaymentRequest;
import com.easy.order.dto.request.CreateProductRequest;
import com.easy.order.dto.request.CreateUserRequest;
import com.easy.order.dto.request.LoginRequest;
import com.easy.order.dto.request.OrderItemRequest;
import com.easy.order.entity.PaymentMethod;
import com.easy.order.entity.Role;
import com.fasterxml.jackson.databind.JsonNode;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PaymentIntegrationTest {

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
    void payOrder_shouldMarkPaidAndDeductInventory() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String adminToken = register("Admin", "admin-pay-" + suffix + "@example.com", Role.ADMIN);
        String customerToken = register("Customer", "cust-pay-" + suffix + "@example.com", Role.CUSTOMER);

        CreateProductRequest productRequest = new CreateProductRequest(
                "Pay Widget", "For payment test", "SKU-PAY-" + suffix,
                new BigDecimal("30.00"), "Electronics", 20
        );
        MvcResult createProduct = mockMvc.perform(post("/api/v1/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(productRequest)))
                .andExpect(status().isCreated())
                .andReturn();
        long productId = objectMapper.readTree(createProduct.getResponse().getContentAsString()).get("id").asLong();

        CreateOrderRequest orderRequest = new CreateOrderRequest(List.of(new OrderItemRequest(productId, 4)));
        MvcResult createOrder = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderRequest)))
                .andExpect(status().isCreated())
                .andReturn();
        long orderId = objectMapper.readTree(createOrder.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/v1/products/{id}/inventory", productId)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reservedQuantity").value(4))
                .andExpect(jsonPath("$.availableQuantity").value(16));

        String idempotencyKey = "pay-" + suffix;
        CreatePaymentRequest paymentRequest = new CreatePaymentRequest(idempotencyKey, PaymentMethod.WALLET);
        MvcResult payResult = mockMvc.perform(post("/api/v1/orders/{orderId}/payments", orderId)
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(paymentRequest)))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode payment = objectMapper.readTree(payResult.getResponse().getContentAsString());
        long paymentId = payment.get("id").asLong();
        assertThat(payment.get("status").asText()).isIn("PROCESSING", "COMPLETED");

        mockMvc.perform(get("/api/v1/orders/{orderId}/payments/{paymentId}", orderId, paymentId)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.transactionRef").isNotEmpty());

        mockMvc.perform(get("/api/v1/orders/{id}", orderId)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));

        mockMvc.perform(get("/api/v1/products/{id}/inventory", productId)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(16))
                .andExpect(jsonPath("$.reservedQuantity").value(0))
                .andExpect(jsonPath("$.availableQuantity").value(16));
    }

    @Test
    void payOrder_shouldBeIdempotent_withSameKey() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String adminToken = register("Admin", "admin-idem-" + suffix + "@example.com", Role.ADMIN);
        String customerToken = register("Customer", "cust-idem-" + suffix + "@example.com", Role.CUSTOMER);

        CreateProductRequest productRequest = new CreateProductRequest(
                "Idem Widget", null, "SKU-IDEM-" + suffix, new BigDecimal("10.00"), null, 5
        );
        MvcResult createProduct = mockMvc.perform(post("/api/v1/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(productRequest)))
                .andExpect(status().isCreated())
                .andReturn();
        long productId = objectMapper.readTree(createProduct.getResponse().getContentAsString()).get("id").asLong();

        CreateOrderRequest orderRequest = new CreateOrderRequest(List.of(new OrderItemRequest(productId, 1)));
        MvcResult createOrder = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderRequest)))
                .andExpect(status().isCreated())
                .andReturn();
        long orderId = objectMapper.readTree(createOrder.getResponse().getContentAsString()).get("id").asLong();

        String idempotencyKey = "idem-" + suffix;
        CreatePaymentRequest paymentRequest = new CreatePaymentRequest(idempotencyKey, PaymentMethod.WALLET);

        MvcResult first = mockMvc.perform(post("/api/v1/orders/{orderId}/payments", orderId)
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(paymentRequest)))
                .andExpect(status().isCreated())
                .andReturn();
        long firstPaymentId = objectMapper.readTree(first.getResponse().getContentAsString()).get("id").asLong();

        MvcResult second = mockMvc.perform(post("/api/v1/orders/{orderId}/payments", orderId)
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(paymentRequest)))
                .andExpect(status().isCreated())
                .andReturn();
        long secondPaymentId = objectMapper.readTree(second.getResponse().getContentAsString()).get("id").asLong();

        assertThat(secondPaymentId).isEqualTo(firstPaymentId);

        mockMvc.perform(get("/api/v1/orders/{id}", orderId)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));
    }

    @Test
    void payOrder_shouldFail_whenCardDeclined() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String adminToken = register("Admin", "admin-fail-" + suffix + "@example.com", Role.ADMIN);
        String customerToken = register("Customer", "cust-fail-" + suffix + "@example.com", Role.CUSTOMER);

        CreateProductRequest productRequest = new CreateProductRequest(
                "Fail Widget", null, "SKU-FAIL-" + suffix, new BigDecimal("10.00"), null, 5
        );
        MvcResult createProduct = mockMvc.perform(post("/api/v1/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(productRequest)))
                .andExpect(status().isCreated())
                .andReturn();
        long productId = objectMapper.readTree(createProduct.getResponse().getContentAsString()).get("id").asLong();

        CreateOrderRequest orderRequest = new CreateOrderRequest(List.of(new OrderItemRequest(productId, 1)));
        MvcResult createOrder = mockMvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderRequest)))
                .andExpect(status().isCreated())
                .andReturn();
        long orderId = objectMapper.readTree(createOrder.getResponse().getContentAsString()).get("id").asLong();

        CreatePaymentRequest paymentRequest = new CreatePaymentRequest("decline-" + suffix, PaymentMethod.CARD);
        MvcResult payResult = mockMvc.perform(post("/api/v1/orders/{orderId}/payments", orderId)
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(paymentRequest)))
                .andExpect(status().isCreated())
                .andReturn();
        long paymentId = objectMapper.readTree(payResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/v1/orders/{orderId}/payments/{paymentId}", orderId, paymentId)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.failureReason").isNotEmpty());

        mockMvc.perform(get("/api/v1/orders/{id}", orderId)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));
    }
}
