package com.easy.order.controller;

import com.easy.order.dto.response.LowStockProductResponse;
import com.easy.order.service.AdminInventoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/inventory")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin - Inventory", description = "Admin inventory management")
public class AdminInventoryController {

    private final AdminInventoryService adminInventoryService;

    public AdminInventoryController(AdminInventoryService adminInventoryService) {
        this.adminInventoryService = adminInventoryService;
    }

    @GetMapping("/low-stock")
    @Operation(summary = "Low stock alert", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<List<LowStockProductResponse>> lowStock() {
        return ResponseEntity.ok(adminInventoryService.lowStock());
    }
}
