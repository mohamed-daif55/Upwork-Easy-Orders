package com.easy.order.service.impl;

import com.easy.order.dto.request.CreatePaymentRequest;
import com.easy.order.dto.response.PaymentResponse;
import com.easy.order.exception.ResourceNotFoundException;
import com.easy.order.exception.UnauthorizedAccessException;
import com.easy.order.entity.AuditAction;
import com.easy.order.entity.Order;
import com.easy.order.entity.OrderStatus;
import com.easy.order.entity.Payment;
import com.easy.order.entity.PaymentStatus;
import com.easy.order.entity.Role;
import com.easy.order.entity.User;
import com.easy.order.mapper.PaymentMapper;
import com.easy.order.repository.OrderRepository;
import com.easy.order.repository.PaymentRepository;
import com.easy.order.repository.UserRepository;
import com.easy.order.service.AuditLogService;
import com.easy.order.service.PaymentService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;

@Service
public class PaymentServiceImpl implements PaymentService {

    private final PaymentRepository paymentRepository;
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final PaymentAsyncProcessor paymentAsyncProcessor;
    private final AuditLogService auditLogService;
    private final PaymentMapper paymentMapper;

    public PaymentServiceImpl(
            PaymentRepository paymentRepository,
            OrderRepository orderRepository,
            UserRepository userRepository,
            PaymentAsyncProcessor paymentAsyncProcessor,
            AuditLogService auditLogService,
            PaymentMapper paymentMapper
    ) {
        this.paymentRepository = paymentRepository;
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.paymentAsyncProcessor = paymentAsyncProcessor;
        this.auditLogService = auditLogService;
        this.paymentMapper = paymentMapper;
    }

    @Override
    @Transactional
    public PaymentResponse initiatePayment(Long orderId, CreatePaymentRequest request, String authenticatedEmail) {
        User user = resolveUser(authenticatedEmail);

        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));
        authorize(order, user);

        Payment existing = paymentRepository.findByOrderIdAndIdempotencyKey(orderId, request.idempotencyKey())
                .orElse(null);
        if (existing != null) {
            return paymentMapper.toResponse(existing);
        }

        if (order.getStatus() != OrderStatus.PENDING) {
            throw new IllegalStateException("Only pending orders can be paid");
        }

        if (paymentRepository.existsByOrderIdAndStatusIn(orderId, List.of(PaymentStatus.PROCESSING, PaymentStatus.COMPLETED))) {
            throw new IllegalStateException("A payment is already in progress or completed for this order");
        }

        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setAmount(order.getTotalAmount());
        payment.setPaymentMethod(request.paymentMethod());
        payment.setIdempotencyKey(request.idempotencyKey());
        payment.setStatus(PaymentStatus.PROCESSING);

        try {
            Payment saved = paymentRepository.save(payment);
            auditLogService.log("PAYMENT", saved.getId(), AuditAction.PAYMENT_INITIATED, authenticatedEmail,
                    null, PaymentStatus.PROCESSING.name(),
                    "Method: " + request.paymentMethod() + ", key: " + request.idempotencyKey());
            Long paymentId = saved.getId();
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    paymentAsyncProcessor.processAsync(paymentId);
                }
            });
            return paymentMapper.toResponse(saved);
        } catch (DataIntegrityViolationException ex) {
            Payment raced = paymentRepository.findByOrderIdAndIdempotencyKey(orderId, request.idempotencyKey())
                    .orElseThrow(() -> ex);
            return paymentMapper.toResponse(raced);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentResponse getById(Long orderId, Long paymentId, String authenticatedEmail) {
        User user = resolveUser(authenticatedEmail);
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));
        authorize(order, user);

        Payment payment = paymentRepository.findByIdAndOrderId(paymentId, orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found with id: " + paymentId));
        return paymentMapper.toResponse(payment);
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
