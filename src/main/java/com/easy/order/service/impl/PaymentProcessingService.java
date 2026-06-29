package com.easy.order.service.impl;

import com.easy.order.event.DomainEventPublisher;
import com.easy.order.event.PaymentCompletedEvent;
import com.easy.order.event.PaymentFailedEvent;
import com.easy.order.entity.AuditAction;
import com.easy.order.entity.Order;
import com.easy.order.entity.OrderItem;
import com.easy.order.entity.OrderStatus;
import com.easy.order.entity.Payment;
import com.easy.order.entity.PaymentStatus;
import com.easy.order.repository.OrderRepository;
import com.easy.order.repository.PaymentRepository;
import com.easy.order.service.AuditLogService;
import com.easy.order.service.InventoryService;
import com.easy.order.service.PaymentGateway;
import com.easy.order.service.PaymentResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentProcessingService {

    private final PaymentRepository paymentRepository;
    private final OrderRepository orderRepository;
    private final InventoryService inventoryService;
    private final PaymentGateway paymentGateway;
    private final AuditLogService auditLogService;
    private final DomainEventPublisher domainEventPublisher;

    public PaymentProcessingService(
            PaymentRepository paymentRepository,
            OrderRepository orderRepository,
            InventoryService inventoryService,
            PaymentGateway paymentGateway,
            AuditLogService auditLogService,
            DomainEventPublisher domainEventPublisher
    ) {
        this.paymentRepository = paymentRepository;
        this.orderRepository = orderRepository;
        this.inventoryService = inventoryService;
        this.paymentGateway = paymentGateway;
        this.auditLogService = auditLogService;
        this.domainEventPublisher = domainEventPublisher;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void process(Long paymentId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new IllegalStateException("Payment not found: " + paymentId));

        if (payment.getStatus() != PaymentStatus.PROCESSING) {
            return;
        }

        Order order = orderRepository.findByIdWithItems(payment.getOrder().getId())
                .orElseThrow(() -> new IllegalStateException("Order not found for payment: " + paymentId));

        if (order.getStatus() != OrderStatus.PENDING) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason("Order is no longer pending");
            paymentRepository.save(payment);
            return;
        }

        PaymentResult result = paymentGateway.charge(payment);
        if (result.success()) {
            for (OrderItem item : order.getItems()) {
                inventoryService.fulfill(item.getProduct().getId(), item.getQuantity());
            }
            order.setStatus(OrderStatus.PAID);
            payment.setStatus(PaymentStatus.COMPLETED);
            payment.setTransactionRef(result.transactionRef());
            payment.setFailureReason(null);

            orderRepository.save(order);
            paymentRepository.save(payment);

            auditLogService.log("PAYMENT", paymentId, AuditAction.PAYMENT_COMPLETED, order.getUser().getEmail(),
                    PaymentStatus.PROCESSING.name(), PaymentStatus.COMPLETED.name(),
                    "Transaction ref: " + result.transactionRef());

            domainEventPublisher.publishAfterCommit(new PaymentCompletedEvent(
                    paymentId, order.getId(), order.getUser().getId(),
                    order.getUser().getEmail(), result.transactionRef()
            ));
        } else {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason(result.failureReason());

            orderRepository.save(order);
            paymentRepository.save(payment);

            auditLogService.log("PAYMENT", paymentId, AuditAction.PAYMENT_FAILED, order.getUser().getEmail(),
                    PaymentStatus.PROCESSING.name(), PaymentStatus.FAILED.name(), result.failureReason());

            domainEventPublisher.publishAfterCommit(new PaymentFailedEvent(
                    paymentId, order.getId(), order.getUser().getId(),
                    order.getUser().getEmail(), result.failureReason()
            ));
        }
    }
}
