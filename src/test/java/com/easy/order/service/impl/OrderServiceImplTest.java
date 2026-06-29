package com.easy.order.service.impl;

import com.easy.order.dto.request.CreateOrderRequest;
import com.easy.order.dto.request.OrderItemRequest;
import com.easy.order.dto.response.OrderResponse;
import com.easy.order.exception.InsufficientStockException;
import com.easy.order.exception.ResourceNotFoundException;
import com.easy.order.exception.UnauthorizedAccessException;
import com.easy.order.entity.Order;
import com.easy.order.entity.OrderItem;
import com.easy.order.entity.OrderStatus;
import com.easy.order.entity.Product;
import com.easy.order.entity.Role;
import com.easy.order.entity.User;
import com.easy.order.repository.OrderRepository;
import com.easy.order.repository.ProductRepository;
import com.easy.order.repository.UserRepository;
import com.easy.order.service.AuditLogService;
import com.easy.order.service.InventoryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import com.easy.order.mapper.OrderMapper;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import com.easy.order.event.DomainEventPublisher;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private InventoryService inventoryService;

    @Mock
    private AuditLogService auditLogService;

    @Mock
    private DomainEventPublisher domainEventPublisher;

    @Spy
    private OrderMapper orderMapper = new OrderMapper();

    @InjectMocks
    private OrderServiceImpl orderService;

    private User customer;
    private Product product;

    private static final String CUSTOMER_EMAIL = "daif@example.com";

    @BeforeEach
    void setUp() {
        customer = new User();
        customer.setId(1L);
        customer.setEmail(CUSTOMER_EMAIL);
        customer.setRole(Role.CUSTOMER);

        product = new Product();
        product.setId(10L);
        product.setName("Widget");
        product.setSku("SKU-001");
        product.setPrice(new BigDecimal("10.00"));
        product.setActive(true);
    }

    private Order orderOwnedBy(User owner, OrderStatus status) {
        Order order = new Order();
        order.setId(100L);
        order.setUser(owner);
        order.setStatus(status);
        order.setTotalAmount(new BigDecimal("20.00"));
        OrderItem item = new OrderItem();
        item.setId(1L);
        item.setProduct(product);
        item.setQuantity(2);
        item.setUnitPrice(product.getPrice());
        item.setSubtotal(new BigDecimal("20.00"));
        order.addItem(item);
        return order;
    }

    @Test
    void create_shouldReserveStockAndPersistOrder() {
        CreateOrderRequest request = new CreateOrderRequest(List.of(new OrderItemRequest(10L, 2)));
        when(userRepository.findByEmail(CUSTOMER_EMAIL)).thenReturn(Optional.of(customer));
        when(productRepository.findById(10L)).thenReturn(Optional.of(product));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order o = invocation.getArgument(0);
            o.setId(100L);
            return o;
        });

        OrderResponse response = orderService.create(request, CUSTOMER_EMAIL);

        assertThat(response.status()).isEqualTo(OrderStatus.PENDING);
        assertThat(response.totalAmount()).isEqualByComparingTo("20.00");
        assertThat(response.items()).hasSize(1);
        assertThat(response.items().get(0).quantity()).isEqualTo(2);
        verify(inventoryService).reserve(10L, 2);
        verify(orderRepository).save(any(Order.class));
    }

    @Test
    void create_shouldThrowAndNotPersist_whenStockInsufficient() {
        CreateOrderRequest request = new CreateOrderRequest(List.of(new OrderItemRequest(10L, 5)));
        when(userRepository.findByEmail(CUSTOMER_EMAIL)).thenReturn(Optional.of(customer));
        when(productRepository.findById(10L)).thenReturn(Optional.of(product));
        doThrow(new InsufficientStockException("out of stock"))
                .when(inventoryService).reserve(10L, 5);

        assertThatThrownBy(() -> orderService.create(request, CUSTOMER_EMAIL))
                .isInstanceOf(InsufficientStockException.class);

        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void create_shouldThrow_whenProductNotFound() {
        CreateOrderRequest request = new CreateOrderRequest(List.of(new OrderItemRequest(99L, 1)));
        when(userRepository.findByEmail(CUSTOMER_EMAIL)).thenReturn(Optional.of(customer));
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.create(request, CUSTOMER_EMAIL))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(inventoryService, never()).reserve(anyLong(), anyInt());
    }

    @Test
    void create_shouldThrow_whenProductInactive() {
        product.setActive(false);
        CreateOrderRequest request = new CreateOrderRequest(List.of(new OrderItemRequest(10L, 1)));
        when(userRepository.findByEmail(CUSTOMER_EMAIL)).thenReturn(Optional.of(customer));
        when(productRepository.findById(10L)).thenReturn(Optional.of(product));

        assertThatThrownBy(() -> orderService.create(request, CUSTOMER_EMAIL))
                .isInstanceOf(IllegalArgumentException.class);

        verify(inventoryService, never()).reserve(anyLong(), anyInt());
    }

    @Test
    void getById_shouldReturnOrder_whenOwner() {
        when(userRepository.findByEmail(CUSTOMER_EMAIL)).thenReturn(Optional.of(customer));
        when(orderRepository.findByIdWithItems(100L)).thenReturn(Optional.of(orderOwnedBy(customer, OrderStatus.PENDING)));

        OrderResponse response = orderService.getById(100L, CUSTOMER_EMAIL);

        assertThat(response.id()).isEqualTo(100L);
        assertThat(response.userId()).isEqualTo(1L);
    }

    @Test
    void getById_shouldThrow_whenNotOwnerOrAdmin() {
        User other = new User();
        other.setId(2L);
        other.setEmail("other@example.com");
        other.setRole(Role.CUSTOMER);

        when(userRepository.findByEmail("other@example.com")).thenReturn(Optional.of(other));
        when(orderRepository.findByIdWithItems(100L)).thenReturn(Optional.of(orderOwnedBy(customer, OrderStatus.PENDING)));

        assertThatThrownBy(() -> orderService.getById(100L, "other@example.com"))
                .isInstanceOf(UnauthorizedAccessException.class);
    }

    @Test
    void cancel_shouldReleaseStockAndSetCancelled() {
        Order order = orderOwnedBy(customer, OrderStatus.PENDING);
        when(userRepository.findByEmail(CUSTOMER_EMAIL)).thenReturn(Optional.of(customer));
        when(orderRepository.findByIdWithItems(100L)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OrderResponse response = orderService.cancel(100L, CUSTOMER_EMAIL);

        assertThat(response.status()).isEqualTo(OrderStatus.CANCELLED);
        verify(inventoryService).release(10L, 2);
    }

    @Test
    void cancel_shouldThrow_whenOrderNotPending() {
        Order order = orderOwnedBy(customer, OrderStatus.PAID);
        when(userRepository.findByEmail(CUSTOMER_EMAIL)).thenReturn(Optional.of(customer));
        when(orderRepository.findByIdWithItems(100L)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> orderService.cancel(100L, CUSTOMER_EMAIL))
                .isInstanceOf(IllegalStateException.class);

        verify(inventoryService, never()).release(eq(10L), anyInt());
        verify(orderRepository, never()).save(any(Order.class));
    }
}
