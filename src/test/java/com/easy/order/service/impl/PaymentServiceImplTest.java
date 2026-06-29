package com.easy.order.service.impl;

import com.easy.order.dto.request.CreatePaymentRequest;
import com.easy.order.dto.response.PaymentResponse;
import com.easy.order.exception.ResourceNotFoundException;
import com.easy.order.exception.UnauthorizedAccessException;
import com.easy.order.entity.Order;
import com.easy.order.entity.OrderStatus;
import com.easy.order.entity.Payment;
import com.easy.order.entity.PaymentMethod;
import com.easy.order.entity.PaymentStatus;
import com.easy.order.entity.Role;
import com.easy.order.entity.User;
import com.easy.order.mapper.PaymentMapper;
import com.easy.order.repository.OrderRepository;
import com.easy.order.repository.PaymentRepository;
import com.easy.order.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceImplTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PaymentAsyncProcessor paymentAsyncProcessor;

    @Mock
    private com.easy.order.service.AuditLogService auditLogService;

    @Spy
    private PaymentMapper paymentMapper = new PaymentMapper();

    @InjectMocks
    private PaymentServiceImpl paymentService;

    private User customer;
    private Order order;

    @BeforeEach
    void setUp() {
        customer = new User();
        customer.setId(1L);
        customer.setEmail("daif@example.com");
        customer.setRole(Role.CUSTOMER);

        order = new Order();
        order.setId(100L);
        order.setUser(customer);
        order.setStatus(OrderStatus.PENDING);
        order.setTotalAmount(new BigDecimal("50.00"));
    }

    @Test
    void initiatePayment_shouldCreatePaymentAndScheduleProcessing() {
        CreatePaymentRequest request = new CreatePaymentRequest("key-1", PaymentMethod.WALLET);
        when(userRepository.findByEmail("daif@example.com")).thenReturn(Optional.of(customer));
        when(orderRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(order));
        when(paymentRepository.findByOrderIdAndIdempotencyKey(100L, "key-1")).thenReturn(Optional.empty());
        when(paymentRepository.existsByOrderIdAndStatusIn(any(), any())).thenReturn(false);
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> {
            Payment p = invocation.getArgument(0);
            p.setId(200L);
            return p;
        });

        TransactionSynchronizationManager.initSynchronization();
        try {
            PaymentResponse response = paymentService.initiatePayment(100L, request, "daif@example.com");

            assertThat(response.id()).isEqualTo(200L);
            assertThat(response.status()).isEqualTo(PaymentStatus.PROCESSING);
            assertThat(response.amount()).isEqualByComparingTo("50.00");

            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(TransactionSynchronization::afterCommit);
            verify(paymentAsyncProcessor).processAsync(200L);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void initiatePayment_shouldReturnExisting_whenIdempotencyKeyMatches() {
        CreatePaymentRequest request = new CreatePaymentRequest("key-1", PaymentMethod.WALLET);
        Payment existing = new Payment();
        existing.setId(200L);
        existing.setOrder(order);
        existing.setAmount(order.getTotalAmount());
        existing.setStatus(PaymentStatus.COMPLETED);
        existing.setPaymentMethod(PaymentMethod.WALLET);
        existing.setIdempotencyKey("key-1");

        when(userRepository.findByEmail("daif@example.com")).thenReturn(Optional.of(customer));
        when(orderRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(order));
        when(paymentRepository.findByOrderIdAndIdempotencyKey(100L, "key-1")).thenReturn(Optional.of(existing));

        PaymentResponse response = paymentService.initiatePayment(100L, request, "daif@example.com");

        assertThat(response.id()).isEqualTo(200L);
        assertThat(response.status()).isEqualTo(PaymentStatus.COMPLETED);
        verify(paymentRepository, never()).save(any());
        verify(paymentAsyncProcessor, never()).processAsync(any());
    }

    @Test
    void initiatePayment_shouldThrow_whenOrderNotPending() {
        order.setStatus(OrderStatus.PAID);
        CreatePaymentRequest request = new CreatePaymentRequest("key-1", PaymentMethod.WALLET);
        when(userRepository.findByEmail("daif@example.com")).thenReturn(Optional.of(customer));
        when(orderRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(order));
        when(paymentRepository.findByOrderIdAndIdempotencyKey(100L, "key-1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> paymentService.initiatePayment(100L, request, "daif@example.com"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void initiatePayment_shouldThrow_whenNotOwner() {
        User other = new User();
        other.setId(2L);
        other.setEmail("other@example.com");
        other.setRole(Role.CUSTOMER);

        CreatePaymentRequest request = new CreatePaymentRequest("key-1", PaymentMethod.WALLET);
        when(userRepository.findByEmail("other@example.com")).thenReturn(Optional.of(other));
        when(orderRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> paymentService.initiatePayment(100L, request, "other@example.com"))
                .isInstanceOf(UnauthorizedAccessException.class);
    }

    @Test
    void getById_shouldReturnPayment_whenAuthorized() {
        Payment payment = new Payment();
        payment.setId(200L);
        payment.setOrder(order);
        payment.setAmount(order.getTotalAmount());
        payment.setStatus(PaymentStatus.COMPLETED);
        payment.setPaymentMethod(PaymentMethod.WALLET);
        payment.setIdempotencyKey("key-1");

        when(userRepository.findByEmail("daif@example.com")).thenReturn(Optional.of(customer));
        when(orderRepository.findById(100L)).thenReturn(Optional.of(order));
        when(paymentRepository.findByIdAndOrderId(200L, 100L)).thenReturn(Optional.of(payment));

        PaymentResponse response = paymentService.getById(100L, 200L, "daif@example.com");

        assertThat(response.id()).isEqualTo(200L);
        assertThat(response.transactionRef()).isNull();
    }

    @Test
    void getById_shouldThrow_whenPaymentNotFound() {
        when(userRepository.findByEmail("daif@example.com")).thenReturn(Optional.of(customer));
        when(orderRepository.findById(100L)).thenReturn(Optional.of(order));
        when(paymentRepository.findByIdAndOrderId(200L, 100L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> paymentService.getById(100L, 200L, "daif@example.com"))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
