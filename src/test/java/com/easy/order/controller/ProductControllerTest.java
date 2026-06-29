package com.easy.order.controller;

import com.easy.order.config.JwtProperties;
import com.easy.order.config.SecurityConfig;
import com.easy.order.dto.request.CreateProductRequest;
import com.easy.order.dto.response.InventoryResponse;
import com.easy.order.dto.response.PagedResponse;
import com.easy.order.dto.response.ProductResponse;
import com.easy.order.exception.GlobalExceptionHandler;
import com.easy.order.security.CustomUserDetailsService;
import com.easy.order.security.JwtAuthFilter;
import com.easy.order.security.JwtService;
import com.easy.order.service.InventoryService;
import com.easy.order.service.ProductService;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ProductController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, SecurityConfig.class})
class ProductControllerTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;

    @MockitoBean
    private InventoryService inventoryService;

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
    void create_shouldReturn201_whenAdmin() throws Exception {
        CreateProductRequest request = new CreateProductRequest(
                "Widget", "Desc", "SKU-001", new BigDecimal("19.99"), "Electronics", 50
        );
        ProductResponse response = new ProductResponse(
                1L, "Widget", "Desc", "SKU-001", new BigDecimal("19.99"),
                "Electronics", true, 50, Instant.now(), Instant.now()
        );

        when(productService.create(any(CreateProductRequest.class), any())).thenReturn(response);

        mockMvc.perform(post("/api/v1/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.sku").value("SKU-001"));
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void create_shouldReturn403_whenNotAdmin() throws Exception {
        CreateProductRequest request = new CreateProductRequest(
                "Widget", null, "SKU-001", new BigDecimal("19.99"), null, 0
        );

        mockMvc.perform(post("/api/v1/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void create_shouldReturn400_whenValidationFails() throws Exception {
        CreateProductRequest request = new CreateProductRequest(
                "", null, "", new BigDecimal("-1"), null, -1
        );

        mockMvc.perform(post("/api/v1/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors").isArray());
    }

    @Test
    @WithMockUser
    void getById_shouldReturn200_whenProductExists() throws Exception {
        ProductResponse response = new ProductResponse(
                1L, "Widget", "Desc", "SKU-001", new BigDecimal("19.99"),
                "Electronics", true, 50, Instant.now(), Instant.now()
        );
        when(productService.getById(1L)).thenReturn(response);

        mockMvc.perform(get("/api/v1/products/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    @WithMockUser
    void list_shouldReturn200_withPagedResults() throws Exception {
        ProductResponse product = new ProductResponse(
                1L, "Widget", "Desc", "SKU-001", new BigDecimal("19.99"),
                "Electronics", true, 50, Instant.now(), Instant.now()
        );
        PagedResponse<ProductResponse> page = new PagedResponse<>(List.of(product), 0, 20, 1, 1);
        when(productService.list(any(), eq(null))).thenReturn(page);

        mockMvc.perform(get("/api/v1/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content[0].sku").value("SKU-001"));
    }

    @Test
    @WithMockUser
    void getInventory_shouldReturn200_whenInventoryExists() throws Exception {
        InventoryResponse response = new InventoryResponse(1L, 100, 10, 90, Instant.now());
        when(inventoryService.getByProductId(1L)).thenReturn(response);

        mockMvc.perform(get("/api/v1/products/1/inventory"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableQuantity").value(90));
    }
}
