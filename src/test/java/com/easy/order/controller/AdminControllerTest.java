package com.easy.order.controller;

import com.easy.order.config.JwtProperties;
import com.easy.order.config.SecurityConfig;
import com.easy.order.dto.response.DailySalesReportResponse;
import com.easy.order.dto.response.LowStockProductResponse;
import com.easy.order.dto.response.OrderResponse;
import com.easy.order.dto.response.PagedResponse;
import com.easy.order.dto.request.UpdateOrderStatusRequest;
import com.easy.order.exception.GlobalExceptionHandler;
import com.easy.order.entity.OrderStatus;
import com.easy.order.security.CustomUserDetailsService;
import com.easy.order.security.JwtAuthFilter;
import com.easy.order.security.JwtService;
import com.easy.order.service.AdminInventoryService;
import com.easy.order.service.AdminOrderService;
import com.easy.order.service.AdminReportService;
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
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {AdminOrderController.class, AdminReportController.class, AdminInventoryController.class})
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, SecurityConfig.class})
class AdminControllerTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AdminOrderService adminOrderService;

    @MockitoBean
    private AdminReportService adminReportService;

    @MockitoBean
    private AdminInventoryService adminInventoryService;

    @MockitoBean
    private JwtAuthFilter jwtAuthFilter;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @MockitoBean
    private JwtProperties jwtProperties;

    @Test
    @WithMockUser(roles = "ADMIN")
    void listOrders_shouldReturn200() throws Exception {
        PagedResponse<OrderResponse> page = new PagedResponse<>(List.of(), 0, 20, 0, 0);
        when(adminOrderService.listAll(any(), eq(null))).thenReturn(page);

        mockMvc.perform(get("/api/v1/admin/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void listOrders_shouldReturn403_whenNotAdmin() throws Exception {
        mockMvc.perform(get("/api/v1/admin/orders"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = "ADMIN")
    void updateStatus_shouldReturn200() throws Exception {
        OrderResponse response = new OrderResponse(
                1L, 1L, OrderStatus.FULFILLED, new BigDecimal("50.00"), List.of(), null, null
        );
        when(adminOrderService.updateStatus(eq(1L), any(UpdateOrderStatusRequest.class), eq("admin@example.com")))
                .thenReturn(response);

        mockMvc.perform(put("/api/v1/admin/orders/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateOrderStatusRequest(OrderStatus.FULFILLED))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FULFILLED"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void dailyReport_shouldReturn200() throws Exception {
        when(adminReportService.dailySales(any())).thenReturn(
                new DailySalesReportResponse(LocalDate.now(), 5, new BigDecimal("250.00"))
        );

        mockMvc.perform(get("/api/v1/admin/reports/daily"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderCount").value(5));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void lowStock_shouldReturn200() throws Exception {
        when(adminInventoryService.lowStock()).thenReturn(List.of(
                new LowStockProductResponse(1L, "Widget", "SKU-1", 5, 0, 5)
        ));

        mockMvc.perform(get("/api/v1/admin/inventory/low-stock"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sku").value("SKU-1"));
    }
}
