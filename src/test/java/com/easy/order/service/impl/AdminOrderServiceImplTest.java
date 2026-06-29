package com.easy.order.service.impl;

import com.easy.order.dto.request.UpdateOrderStatusRequest;
import com.easy.order.event.OrderStatusChangedEvent;
import com.easy.order.exception.ResourceNotFoundException;
import com.easy.order.entity.Order;
import com.easy.order.entity.OrderStatus;
import com.easy.order.entity.Role;
import com.easy.order.entity.User;
import com.easy.order.repository.OrderRepository;
import com.easy.order.service.AuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import com.easy.order.mapper.OrderMapper;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import com.easy.order.event.DomainEventPublisher;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminOrderServiceImplTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private AuditLogService auditLogService;

    @Mock
    private DomainEventPublisher domainEventPublisher;

    @Spy
    private OrderMapper orderMapper = new OrderMapper();

    @InjectMocks
    private AdminOrderServiceImpl adminOrderService;

    private Order order;
    private User customer;

    @BeforeEach
    void setUp() {
        customer = new User();
        customer.setId(1L);
        customer.setEmail("cust@example.com");
        customer.setRole(Role.CUSTOMER);

        order = new Order();
        order.setId(10L);
        order.setUser(customer);
        order.setStatus(OrderStatus.PAID);
        order.setTotalAmount(new BigDecimal("100.00"));
    }

    @Test
    void updateStatus_shouldFulfillPaidOrder() {
        when(orderRepository.findByIdWithItems(10L)).thenReturn(Optional.of(order));
        when(orderRepository.save(order)).thenReturn(order);

        adminOrderService.updateStatus(10L, new UpdateOrderStatusRequest(OrderStatus.FULFILLED), "admin@example.com");

        assertThat(order.getStatus()).isEqualTo(OrderStatus.FULFILLED);
        verify(auditLogService).log(any(), any(), any(), any(), any(), any(), any());
        ArgumentCaptor<OrderStatusChangedEvent> captor = ArgumentCaptor.forClass(OrderStatusChangedEvent.class);
        verify(domainEventPublisher).publishAfterCommit(captor.capture());
        assertThat(captor.getValue().newStatus()).isEqualTo(OrderStatus.FULFILLED);
    }

    @Test
    void updateStatus_shouldRejectInvalidTransition() {
        order.setStatus(OrderStatus.FULFILLED);
        when(orderRepository.findByIdWithItems(10L)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> adminOrderService.updateStatus(
                10L, new UpdateOrderStatusRequest(OrderStatus.PAID), "admin@example.com"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void updateStatus_shouldThrow_whenOrderNotFound() {
        when(orderRepository.findByIdWithItems(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminOrderService.updateStatus(
                99L, new UpdateOrderStatusRequest(OrderStatus.FULFILLED), "admin@example.com"))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
