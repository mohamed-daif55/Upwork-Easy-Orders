package com.easy.order.service.impl;

import com.easy.order.entity.Order;
import com.easy.order.entity.OrderItem;
import com.easy.order.entity.OrderStatus;
import com.easy.order.entity.Payment;
import com.easy.order.entity.PaymentMethod;
import com.easy.order.entity.PaymentStatus;
import com.easy.order.entity.Product;
import com.easy.order.entity.User;
import com.easy.order.repository.OrderRepository;
import com.easy.order.repository.PaymentRepository;
import com.easy.order.service.AuditLogService;
import com.easy.order.service.InventoryService;
import com.easy.order.service.PaymentGateway;
import com.easy.order.service.PaymentResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.easy.order.event.DomainEventPublisher;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentProcessingServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private InventoryService inventoryService;

    @Mock
    private PaymentGateway paymentGateway;

    @Mock
    private AuditLogService auditLogService;

    @Mock
    private DomainEventPublisher domainEventPublisher;

    @InjectMocks
    private PaymentProcessingService paymentProcessingService;

    private Order order;
    private Payment payment;
    private Product product;

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setId(1L);

        product = new Product();
        product.setId(10L);
        product.setPrice(new BigDecimal("25.00"));

        order = new Order();
        order.setId(100L);
        order.setUser(user);
        order.setStatus(OrderStatus.PENDING);
        order.setTotalAmount(new BigDecimal("50.00"));

        OrderItem item = new OrderItem();
        item.setProduct(product);
        item.setQuantity(2);
        order.addItem(item);

        payment = new Payment();
        payment.setId(200L);
        payment.setOrder(order);
        payment.setAmount(order.getTotalAmount());
        payment.setStatus(PaymentStatus.PROCESSING);
        payment.setPaymentMethod(PaymentMethod.WALLET);
        payment.setIdempotencyKey("key-1");
    }

    @Test
    void process_shouldMarkPaidAndFulfillInventory_whenGatewaySucceeds() {
        when(paymentRepository.findById(200L)).thenReturn(Optional.of(payment));
        when(orderRepository.findByIdWithItems(100L)).thenReturn(Optional.of(order));
        when(paymentGateway.charge(payment)).thenReturn(PaymentResult.succeeded("TXN-123"));
        when(orderRepository.save(order)).thenReturn(order);
        when(paymentRepository.save(payment)).thenReturn(payment);

        paymentProcessingService.process(200L);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.COMPLETED);
        assertThat(payment.getTransactionRef()).isEqualTo("TXN-123");
        verify(inventoryService).fulfill(10L, 2);
    }

    @Test
    void process_shouldMarkFailed_whenGatewayDeclines() {
        when(paymentRepository.findById(200L)).thenReturn(Optional.of(payment));
        when(orderRepository.findByIdWithItems(100L)).thenReturn(Optional.of(order));
        when(paymentGateway.charge(payment)).thenReturn(PaymentResult.failed("Declined"));
        when(orderRepository.save(order)).thenReturn(order);
        when(paymentRepository.save(payment)).thenReturn(payment);

        paymentProcessingService.process(200L);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.FAILED);
        verify(inventoryService, never()).fulfill(10L, 2);
    }

    @Test
    void process_shouldBeIdempotent_whenAlreadyCompleted() {
        payment.setStatus(PaymentStatus.COMPLETED);
        when(paymentRepository.findById(200L)).thenReturn(Optional.of(payment));

        paymentProcessingService.process(200L);

        verify(paymentGateway, never()).charge(payment);
        verify(inventoryService, never()).fulfill(10L, 2);
    }
}
