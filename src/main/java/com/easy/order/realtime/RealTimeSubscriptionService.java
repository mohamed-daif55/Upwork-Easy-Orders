package com.easy.order.realtime;

import com.easy.order.dto.response.InventoryResponse;
import com.easy.order.dto.response.OrderStatusUpdatePayload;
import com.easy.order.entity.Order;
import com.easy.order.entity.Role;
import com.easy.order.entity.User;
import com.easy.order.exception.ResourceNotFoundException;
import com.easy.order.exception.UnauthorizedAccessException;
import com.easy.order.repository.OrderRepository;
import com.easy.order.repository.ProductRepository;
import com.easy.order.repository.UserRepository;
import com.easy.order.service.InventoryService;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;

/**
 * The "connect" side of the feature. When a client opens a stream this is where
 * we check they're actually allowed to see it, register the emitter, and prime
 * the connection with the current state so the UI isn't blank until the next change.
 *
 * <p>Authorization lives here on purpose: the controller just forwards the
 * authenticated email, and we decide here whether that user may watch a given
 * order/product/notification feed.
 */
@Service
public class RealTimeSubscriptionService {

    private final SseEmitterRegistry registry;
    private final RealTimePublisher publisher;
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final InventoryService inventoryService;

    public RealTimeSubscriptionService(
            SseEmitterRegistry registry,
            RealTimePublisher publisher,
            OrderRepository orderRepository,
            UserRepository userRepository,
            ProductRepository productRepository,
            InventoryService inventoryService
    ) {
        this.registry = registry;
        this.publisher = publisher;
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.inventoryService = inventoryService;
    }

    public SseEmitter subscribeToOrderStatus(Long orderId, String authenticatedEmail) throws IOException {
        // Confirm the order exists and that this user owns it (or is an admin)
        // before we ever open a stream to it.
        User user = resolveUser(authenticatedEmail);
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));
        authorizeOrder(order, user);

        String topic = RealTimePublisher.orderStatusTopic(orderId);
        SseEmitter emitter = registry.subscribe(topic);
        // Send the current status immediately; oldStatus is null because this is
        // a snapshot, not a transition.
        publisher.sendInitialEvent(
                emitter,
                RealTimePublisher.EVENT_ORDER_STATUS,
                new OrderStatusUpdatePayload(orderId, null, order.getStatus())
        );
        return emitter;
    }

    public SseEmitter subscribeToInventory(Long productId) throws IOException {
        // Inventory levels aren't user-specific, so no ownership check here —
        // we just make sure the product is real before streaming.
        if (!productRepository.existsById(productId)) {
            throw new ResourceNotFoundException("Product not found with id: " + productId);
        }

        InventoryResponse inventory = inventoryService.getByProductId(productId);
        String topic = RealTimePublisher.inventoryTopic(productId);
        SseEmitter emitter = registry.subscribe(topic);
        // Prime the client with the current stock so it doesn't start out empty.
        publisher.sendInitialEvent(emitter, RealTimePublisher.EVENT_INVENTORY, inventory);
        return emitter;
    }

    public SseEmitter subscribeToNotifications(String authenticatedEmail) throws IOException {
        // A user can only ever subscribe to their own notification feed — the
        // topic is keyed by their own id, so there's nothing extra to authorize.
        User user = resolveUser(authenticatedEmail);
        String topic = RealTimePublisher.notificationsTopic(user.getId());
        return registry.subscribe(topic);
    }

    private User resolveUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));
    }

    // Owners can watch their own order; admins can watch any. Everyone else is
    // turned away before a connection is created.
    private void authorizeOrder(Order order, User user) {
        boolean isOwner = order.getUser().getId().equals(user.getId());
        boolean isAdmin = user.getRole() == Role.ADMIN;
        if (!isOwner && !isAdmin) {
            throw new UnauthorizedAccessException("You are not allowed to access this order");
        }
    }
}
