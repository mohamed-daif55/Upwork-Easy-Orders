package com.easy.order.service.impl;

import com.easy.order.dto.response.OrderResponse;
import com.easy.order.dto.response.PagedResponse;
import com.easy.order.dto.request.UpdateOrderStatusRequest;
import com.easy.order.event.DomainEventPublisher;
import com.easy.order.event.OrderStatusChangedEvent;
import com.easy.order.exception.ResourceNotFoundException;
import com.easy.order.entity.AuditAction;
import com.easy.order.entity.Order;
import com.easy.order.entity.OrderStatus;
import com.easy.order.mapper.OrderMapper;
import com.easy.order.repository.OrderRepository;
import com.easy.order.service.AdminOrderService;
import com.easy.order.service.AuditLogService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminOrderServiceImpl implements AdminOrderService {

    private final OrderRepository orderRepository;
    private final AuditLogService auditLogService;
    private final DomainEventPublisher domainEventPublisher;
    private final OrderMapper orderMapper;

    public AdminOrderServiceImpl(
            OrderRepository orderRepository,
            AuditLogService auditLogService,
            DomainEventPublisher domainEventPublisher,
            OrderMapper orderMapper
    ) {
        this.orderRepository = orderRepository;
        this.auditLogService = auditLogService;
        this.domainEventPublisher = domainEventPublisher;
        this.orderMapper = orderMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<OrderResponse> listAll(Pageable pageable, OrderStatus status) {
        Page<Order> page = (status != null)
                ? orderRepository.findByStatus(status, pageable)
                : orderRepository.findAll(pageable);
        return PagedResponse.from(page.map(orderMapper::toResponse));
    }

    @Override
    @Transactional
    public OrderResponse updateStatus(Long orderId, UpdateOrderStatusRequest request, String adminEmail) {
        Order order = orderRepository.findByIdWithItems(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));

        OrderStatus oldStatus = order.getStatus();
        OrderStatus newStatus = request.status();

        validateTransition(oldStatus, newStatus);

        order.setStatus(newStatus);
        Order saved = orderRepository.save(order);

        auditLogService.log("ORDER", orderId, AuditAction.ORDER_STATUS_CHANGED, adminEmail,
                oldStatus.name(), newStatus.name(), "Admin status update");

        domainEventPublisher.publishAfterCommit(new OrderStatusChangedEvent(
                orderId,
                saved.getUser().getId(),
                saved.getUser().getEmail(),
                oldStatus,
                newStatus
        ));

        return orderMapper.toResponse(saved);
    }

    private void validateTransition(OrderStatus from, OrderStatus to) {
        if (from == to) {
            throw new IllegalStateException("Order is already in status: " + to);
        }
        boolean valid = switch (from) {
            case PAID -> to == OrderStatus.FULFILLED;
            case PENDING -> to == OrderStatus.CANCELLED;
            default -> false;
        };
        if (!valid) {
            throw new IllegalStateException("Cannot transition order from " + from + " to " + to);
        }
    }
}
