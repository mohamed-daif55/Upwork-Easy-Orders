package com.easy.order.controller;

import com.easy.order.dto.request.CreateOrderRequest;
import com.easy.order.dto.response.OrderResponse;
import com.easy.order.dto.response.OrderStatusResponse;
import com.easy.order.dto.response.PagedResponse;
import com.easy.order.entity.OrderStatus;
import com.easy.order.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.User;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/orders")
@Tag(name = "Orders", description = "Order processing endpoints")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    @Operation(summary = "Place a new order", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<OrderResponse> create(
            @Valid @RequestBody CreateOrderRequest request,
            @AuthenticationPrincipal User principal
    ) {
        OrderResponse response = orderService.create(request, principal.getUsername());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get order details", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<OrderResponse> getById(
            @PathVariable Long id,
            @AuthenticationPrincipal User principal
    ) {
        return ResponseEntity.ok(orderService.getById(id, principal.getUsername()));
    }

    @GetMapping("/{id}/status")
    @Operation(summary = "Get order status", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<OrderStatusResponse> getStatus(
            @PathVariable Long id,
            @AuthenticationPrincipal User principal
    ) {
        return ResponseEntity.ok(orderService.getStatus(id, principal.getUsername()));
    }

    @GetMapping
    @Operation(
            summary = "List orders (own orders; all orders for admins)",
            security = @SecurityRequirement(name = "bearerAuth")
    )
    public ResponseEntity<PagedResponse<OrderResponse>> list(
            @RequestParam(required = false) OrderStatus status,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            @AuthenticationPrincipal User principal
    ) {
        return ResponseEntity.ok(orderService.list(pageable, principal.getUsername(), status));
    }

    @PutMapping("/{id}/cancel")
    @Operation(summary = "Cancel an order and release reserved stock", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<OrderResponse> cancel(
            @PathVariable Long id,
            @AuthenticationPrincipal User principal
    ) {
        return ResponseEntity.ok(orderService.cancel(id, principal.getUsername()));
    }
}
