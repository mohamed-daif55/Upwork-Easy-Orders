package com.easy.order.controller;

import com.easy.order.config.JwtProperties;
import com.easy.order.config.SecurityConfig;
import com.easy.order.exception.GlobalExceptionHandler;
import com.easy.order.realtime.RealTimeSubscriptionService;
import com.easy.order.security.CustomUserDetailsService;
import com.easy.order.security.JwtAuthFilter;
import com.easy.order.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = RealTimeController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, SecurityConfig.class})
class RealTimeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RealTimeSubscriptionService subscriptionService;

    @MockitoBean
    private JwtAuthFilter jwtAuthFilter;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @MockitoBean
    private JwtProperties jwtProperties;

    @Test
    @WithMockUser(username = "user@example.com")
    void streamOrderStatus_shouldReturn200() throws Exception {
        when(subscriptionService.subscribeToOrderStatus(anyLong(), eq("user@example.com")))
                .thenReturn(new SseEmitter());

        mockMvc.perform(get("/api/v1/orders/1/status/stream"))
                .andExpect(status().isOk());
    }

    @Test
    void streamInventory_shouldReturn200() throws Exception {
        when(subscriptionService.subscribeToInventory(1L)).thenReturn(new SseEmitter());

        mockMvc.perform(get("/api/v1/products/1/inventory/stream"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "user@example.com")
    void streamNotifications_shouldReturn200() throws Exception {
        when(subscriptionService.subscribeToNotifications("user@example.com")).thenReturn(new SseEmitter());

        mockMvc.perform(get("/api/v1/notifications/stream"))
                .andExpect(status().isOk());
    }
}
