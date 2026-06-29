package com.easy.order.controller;

import com.easy.order.dto.response.AuditLogResponse;
import com.easy.order.dto.response.NotificationResponse;
import com.easy.order.dto.response.PagedResponse;
import com.easy.order.exception.ResourceNotFoundException;
import com.easy.order.entity.User;
import com.easy.order.repository.UserRepository;
import com.easy.order.service.AuditLogService;
import com.easy.order.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Audit & Notifications", description = "Audit trail and user notifications")
public class AuditNotificationController {

    private final AuditLogService auditLogService;
    private final NotificationService notificationService;
    private final UserRepository userRepository;

    public AuditNotificationController(
            AuditLogService auditLogService,
            NotificationService notificationService,
            UserRepository userRepository
    ) {
        this.auditLogService = auditLogService;
        this.notificationService = notificationService;
        this.userRepository = userRepository;
    }

    @GetMapping("/audit/{entityType}/{entityId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "List audit logs for an entity (admin)", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<PagedResponse<AuditLogResponse>> listAuditLogs(
            @PathVariable String entityType,
            @PathVariable Long entityId,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(auditLogService.listByEntity(entityType, entityId, pageable));
    }

    @GetMapping("/notifications")
    @Operation(summary = "List notifications for the authenticated user", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<PagedResponse<NotificationResponse>> listNotifications(
            @AuthenticationPrincipal UserDetails principal,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        User user = userRepository.findByEmail(principal.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return ResponseEntity.ok(notificationService.listForUser(user.getId(), pageable));
    }
}
