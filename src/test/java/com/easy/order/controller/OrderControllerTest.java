package com.easy.order.controller;

import com.easy.order.config.JwtProperties;
import com.easy.order.config.SecurityConfig;
import com.easy.order.dto.request.CreateOrderRequest;
import com.easy.order.dto.request.OrderItemRequest;
import com.easy.order.dto.response.OrderItemResponse;
import com.easy.order.dto.response.OrderResponse;
import com.easy.order.dto.response.PagedResponse;
import com.easy.order.exception.GlobalExceptionHandler;
import com.easy.order.entity.OrderStatus;
import com.easy.order.security.CustomUserDetailsService;
import com.easy.order.security.JwtAuthFilter;
import com.easy.order.security.JwtService;
import com.easy.order.service.OrderService;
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
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = OrderController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, SecurityConfig.class})
class OrderControllerTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderService orderService;

    @MockitoBean
    private JwtAuthFilter jwtAuthFilter;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @MockitoBean
    private JwtProperties jwtProperties;

    private OrderResponse sampleResponse(OrderStatus status) {
        OrderItemResponse item = new OrderItemResponse(
                1L, 10L, "Widget", "SKU-001", 2, new BigDecimal("10.00"), new BigDecimal("20.00")
        );
        return new OrderResponse(
                100L, 1L, status, new BigDecimal("20.00"), List.of(item), Instant.now(), Instant.now()
        );
    }

    @Test
    @WithMockUser(username = "daif@example.com")
    void create_shouldReturn201_whenRequestIsValid() throws Exception {
        CreateOrderRequest request = new CreateOrderRequest(List.of(new OrderItemRequest(10L, 2)));
        when(orderService.create(any(CreateOrderRequest.class), eq("daif@example.com")))
                .thenReturn(sampleResponse(OrderStatus.PENDING));

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.items[0].productId").value(10))
                .andExpect(jsonPath("$.totalAmount").value(20.00));
    }

    @Test
    @WithMockUser(username = "daif@example.com")
    void create_shouldReturn400_whenItemsEmpty() throws Exception {
        CreateOrderRequest request = new CreateOrderRequest(List.of());

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors").isArray());
    }

    @Test
    @WithMockUser(username = "daif@example.com")
    void getById_shouldReturn200() throws Exception {
        when(orderService.getById(eq(100L), eq("daif@example.com")))
                .thenReturn(sampleResponse(OrderStatus.PENDING));

        mockMvc.perform(get("/api/v1/orders/100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(100));
    }

    @Test
    @WithMockUser(username = "daif@example.com")
    void list_shouldReturn200_withPagedResults() throws Exception {
        PagedResponse<OrderResponse> page = new PagedResponse<>(List.of(sampleResponse(OrderStatus.PENDING)), 0, 20, 1, 1);
        when(orderService.list(any(), eq("daif@example.com"), eq(null))).thenReturn(page);

        mockMvc.perform(get("/api/v1/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content[0].id").value(100));
    }

    @Test
    @WithMockUser(username = "daif@example.com")
    void cancel_shouldReturn200_withCancelledStatus() throws Exception {
        when(orderService.cancel(eq(100L), eq("daif@example.com")))
                .thenReturn(sampleResponse(OrderStatus.CANCELLED));

        mockMvc.perform(put("/api/v1/orders/100/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }
}
