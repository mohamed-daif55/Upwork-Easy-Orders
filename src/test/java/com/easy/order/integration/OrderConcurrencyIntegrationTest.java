package com.easy.order.integration;

import com.easy.order.dto.request.CreateOrderRequest;
import com.easy.order.dto.request.CreateProductRequest;
import com.easy.order.dto.request.CreateUserRequest;
import com.easy.order.dto.response.InventoryResponse;
import com.easy.order.dto.request.OrderItemRequest;
import com.easy.order.dto.response.ProductResponse;
import com.easy.order.exception.InsufficientStockException;
import com.easy.order.entity.Role;
import com.easy.order.service.InventoryService;
import com.easy.order.service.OrderService;
import com.easy.order.service.ProductService;
import com.easy.order.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class OrderConcurrencyIntegrationTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private ProductService productService;

    @Autowired
    private UserService userService;

    @Autowired
    private InventoryService inventoryService;

    @Test
    void concurrentOrders_shouldNotOversell() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = "race-" + suffix + "@example.com";
        userService.register(new CreateUserRequest("Racer", email, "password123", Role.CUSTOMER));

        int stock = 5;
        ProductResponse product = productService.create(new CreateProductRequest(
                "Limited Widget", "Only a few", "SKU-RACE-" + suffix,
                new BigDecimal("10.00"), "Electronics", stock
        ), email);
        long productId = product.id();

        int threads = 8;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threads);
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger insufficient = new AtomicInteger();

        for (int i = 0; i < threads; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await();
                    CreateOrderRequest request = new CreateOrderRequest(List.of(new OrderItemRequest(productId, 1)));
                    orderService.create(request, email);
                    successes.incrementAndGet();
                } catch (InsufficientStockException ex) {
                    insufficient.incrementAndGet();
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        boolean finished = doneLatch.await(30, TimeUnit.SECONDS);
        executor.shutdownNow();

        assertThat(finished).isTrue();
        assertThat(successes.get()).isEqualTo(stock);
        assertThat(insufficient.get()).isEqualTo(threads - stock);

        InventoryResponse inventory = inventoryService.getByProductId(productId);
        assertThat(inventory.reservedQuantity()).isEqualTo(stock);
        assertThat(inventory.availableQuantity()).isZero();
    }
}
