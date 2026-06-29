package com.easy.order.controller;

import com.easy.order.dto.request.CreatePaymentRequest;
import com.easy.order.dto.response.PaymentResponse;
import com.easy.order.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.User;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/orders/{orderId}/payments")
@Tag(name = "Payments", description = "Order payment endpoints")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping
    @Operation(summary = "Initiate payment for an order (idempotent)", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<PaymentResponse> initiate(
            @PathVariable Long orderId,
            @Valid @RequestBody CreatePaymentRequest request,
            @AuthenticationPrincipal User principal
    ) {
        PaymentResponse response = paymentService.initiatePayment(orderId, request, principal.getUsername());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{paymentId}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping("/{paymentId}")
    @Operation(summary = "Get payment status", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<PaymentResponse> getById(
            @PathVariable Long orderId,
            @PathVariable Long paymentId,
            @AuthenticationPrincipal User principal
    ) {
        return ResponseEntity.ok(paymentService.getById(orderId, paymentId, principal.getUsername()));
    }
}
