package com.easy.order.controller;

import com.easy.order.config.JwtProperties;
import com.easy.order.config.SecurityConfig;
import com.easy.order.dto.request.CreatePaymentRequest;
import com.easy.order.dto.response.PaymentResponse;
import com.easy.order.exception.GlobalExceptionHandler;
import com.easy.order.entity.PaymentMethod;
import com.easy.order.entity.PaymentStatus;
import com.easy.order.security.CustomUserDetailsService;
import com.easy.order.security.JwtAuthFilter;
import com.easy.order.security.JwtService;
import com.easy.order.service.PaymentService;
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

import java.math.BigDecimal;
import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = PaymentController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, SecurityConfig.class})
class PaymentControllerTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PaymentService paymentService;

    @MockitoBean
    private JwtAuthFilter jwtAuthFilter;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @MockitoBean
    private JwtProperties jwtProperties;

    @Test
    @WithMockUser(username = "daif@example.com")
    void initiate_shouldReturn201_whenRequestIsValid() throws Exception {
        CreatePaymentRequest request = new CreatePaymentRequest("idem-key-1", PaymentMethod.WALLET);
        PaymentResponse response = new PaymentResponse(
                200L, 100L, new BigDecimal("50.00"), PaymentStatus.PROCESSING,
                PaymentMethod.WALLET, "idem-key-1", null, null, Instant.now(), Instant.now()
        );
        when(paymentService.initiatePayment(eq(100L), any(CreatePaymentRequest.class), eq("daif@example.com")))
                .thenReturn(response);

        mockMvc.perform(post("/api/v1/orders/100/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.status").value("PROCESSING"))
                .andExpect(jsonPath("$.idempotencyKey").value("idem-key-1"));
    }

    @Test
    @WithMockUser(username = "daif@example.com")
    void initiate_shouldReturn400_whenIdempotencyKeyMissing() throws Exception {
        String body = "{\"paymentMethod\":\"WALLET\"}";

        mockMvc.perform(post("/api/v1/orders/100/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors").isArray());
    }

    @Test
    @WithMockUser(username = "daif@example.com")
    void getById_shouldReturn200() throws Exception {
        PaymentResponse response = new PaymentResponse(
                200L, 100L, new BigDecimal("50.00"), PaymentStatus.COMPLETED,
                PaymentMethod.WALLET, "idem-key-1", "TXN-123", null, Instant.now(), Instant.now()
        );
        when(paymentService.getById(100L, 200L, "daif@example.com")).thenReturn(response);

        mockMvc.perform(get("/api/v1/orders/100/payments/200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.transactionRef").value("TXN-123"));
    }
}
