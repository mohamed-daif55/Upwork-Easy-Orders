package com.easy.order.service.impl;

import com.easy.order.dto.request.CreateOrderRequest;
import com.easy.order.dto.request.OrderItemRequest;
import com.easy.order.dto.response.OrderResponse;
import com.easy.order.dto.response.OrderStatusResponse;
import com.easy.order.dto.response.PagedResponse;
import com.easy.order.event.DomainEventPublisher;
import com.easy.order.event.OrderCreatedEvent;
import com.easy.order.event.OrderStatusChangedEvent;
import com.easy.order.exception.ResourceNotFoundException;
import com.easy.order.exception.UnauthorizedAccessException;
import com.easy.order.entity.AuditAction;
import com.easy.order.entity.Order;
import com.easy.order.entity.OrderItem;
import com.easy.order.entity.OrderStatus;
import com.easy.order.entity.Product;
import com.easy.order.entity.Role;
import com.easy.order.entity.User;
import com.easy.order.mapper.OrderMapper;
import com.easy.order.repository.OrderRepository;
import com.easy.order.repository.ProductRepository;
import com.easy.order.repository.UserRepository;
import com.easy.order.service.AuditLogService;
import com.easy.order.service.InventoryService;
import com.easy.order.service.OrderService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class OrderServiceImpl implements OrderService {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final InventoryService inventoryService;
    private final AuditLogService auditLogService;
    private final DomainEventPublisher domainEventPublisher;
    private final OrderMapper orderMapper;

    public OrderServiceImpl(
            OrderRepository orderRepository,
            ProductRepository productRepository,
            UserRepository userRepository,
            InventoryService inventoryService,
            AuditLogService auditLogService,
            DomainEventPublisher domainEventPublisher,
            OrderMapper orderMapper
    ) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.inventoryService = inventoryService;
        this.auditLogService = auditLogService;
        this.domainEventPublisher = domainEventPublisher;
        this.orderMapper = orderMapper;
    }

    @Override
    @Transactional
    public OrderResponse create(CreateOrderRequest request, String authenticatedEmail) {
        User user = resolveUser(authenticatedEmail);

        Order order = new Order();
        order.setUser(user);
        order.setStatus(OrderStatus.PENDING);

        BigDecimal total = BigDecimal.ZERO;
        for (OrderItemRequest itemRequest : request.items()) {
            Product product = productRepository.findById(itemRequest.productId())
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + itemRequest.productId()));

            if (!product.isActive()) {
                throw new IllegalArgumentException("Product is not available for ordering: " + product.getId());
            }

            inventoryService.reserve(product.getId(), itemRequest.quantity());

            OrderItem item = new OrderItem();
            item.setProduct(product);
            item.setQuantity(itemRequest.quantity());
            item.setUnitPrice(product.getPrice());
            BigDecimal subtotal = product.getPrice().multiply(BigDecimal.valueOf(itemRequest.quantity()));
            item.setSubtotal(subtotal);
            order.addItem(item);

            total = total.add(subtotal);
        }

        order.setTotalAmount(total);
        Order saved = orderRepository.save(order);

        auditLogService.log("ORDER", saved.getId(), AuditAction.ORDER_CREATED, authenticatedEmail,
                null, OrderStatus.PENDING.name(), "Order placed with " + saved.getItems().size() + " item(s)");

        domainEventPublisher.publishAfterCommit(new OrderCreatedEvent(saved.getId(), user.getId(), user.getEmail()));

        return orderMapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getById(Long id, String authenticatedEmail) {
        User user = resolveUser(authenticatedEmail);
        Order order = orderRepository.findByIdWithItems(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + id));
        authorize(order, user);
        return orderMapper.toResponse(order);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderStatusResponse getStatus(Long id, String authenticatedEmail) {
        User user = resolveUser(authenticatedEmail);
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + id));
        authorize(order, user);
        return new OrderStatusResponse(order.getId(), order.getStatus());
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<OrderResponse> list(Pageable pageable, String authenticatedEmail, OrderStatus status) {
        User user = resolveUser(authenticatedEmail);

        Page<Order> page;
        if (user.getRole() == Role.ADMIN) {
            page = (status != null)
                    ? orderRepository.findByStatus(status, pageable)
                    : orderRepository.findAll(pageable);
        } else {
            page = (status != null)
                    ? orderRepository.findByUserIdAndStatus(user.getId(), status, pageable)
                    : orderRepository.findByUserId(user.getId(), pageable);
        }

        return PagedResponse.from(page.map(orderMapper::toResponse));
    }

    @Override
    @Transactional
    public OrderResponse cancel(Long id, String authenticatedEmail) {
        User user = resolveUser(authenticatedEmail);
        Order order = orderRepository.findByIdWithItems(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + id));
        authorize(order, user);

        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new IllegalStateException("Order is already cancelled");
        }
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new IllegalStateException("Only pending orders can be cancelled");
        }

        OrderStatus oldStatus = order.getStatus();

        for (OrderItem item : order.getItems()) {
            inventoryService.release(item.getProduct().getId(), item.getQuantity());
        }

        order.setStatus(OrderStatus.CANCELLED);
        Order saved = orderRepository.save(order);

        auditLogService.log("ORDER", id, AuditAction.ORDER_CANCELLED, authenticatedEmail,
                oldStatus.name(), OrderStatus.CANCELLED.name(), "Order cancelled by user");

        domainEventPublisher.publishAfterCommit(new OrderStatusChangedEvent(
                id, saved.getUser().getId(), saved.getUser().getEmail(), oldStatus, OrderStatus.CANCELLED
        ));

        return orderMapper.toResponse(saved);
    }

    private User resolveUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));
    }

    private void authorize(Order order, User user) {
        boolean isOwner = order.getUser().getId().equals(user.getId());
        boolean isAdmin = user.getRole() == Role.ADMIN;
        if (!isOwner && !isAdmin) {
            throw new UnauthorizedAccessException("You are not allowed to access this order");
        }
    }
}
