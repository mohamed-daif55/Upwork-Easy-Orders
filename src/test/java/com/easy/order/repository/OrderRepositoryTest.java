package com.easy.order.repository;

import com.easy.order.entity.Inventory;
import com.easy.order.entity.Order;
import com.easy.order.entity.OrderItem;
import com.easy.order.entity.OrderStatus;
import com.easy.order.entity.Product;
import com.easy.order.entity.Role;
import com.easy.order.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class OrderRepositoryTest {

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProductRepository productRepository;

    private User user;
    private Product product;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setName("Buyer");
        user.setEmail("buyer@example.com");
        user.setPasswordHash("hash");
        user.setRole(Role.CUSTOMER);
        user = userRepository.save(user);

        product = new Product();
        product.setName("Widget");
        product.setSku("SKU-REPO-1");
        product.setPrice(new BigDecimal("9.99"));
        product.setActive(true);

        Inventory inventory = new Inventory();
        inventory.setProduct(product);
        inventory.setQuantity(100);
        inventory.setReservedQuantity(0);
        product.setInventory(inventory);
        product = productRepository.save(product);
    }

    private Order persistOrder() {
        Order order = new Order();
        order.setUser(user);
        order.setStatus(OrderStatus.PENDING);

        OrderItem item = new OrderItem();
        item.setProduct(product);
        item.setQuantity(2);
        item.setUnitPrice(product.getPrice());
        item.setSubtotal(product.getPrice().multiply(BigDecimal.valueOf(2)));
        order.addItem(item);
        order.setTotalAmount(item.getSubtotal());

        return orderRepository.save(order);
    }

    @Test
    void findByIdWithItems_shouldLoadOrderAndItems() {
        Order saved = persistOrder();
        orderRepository.flush();

        Optional<Order> found = orderRepository.findByIdWithItems(saved.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getItems()).hasSize(1);
        assertThat(found.get().getItems().get(0).getProduct().getName()).isEqualTo("Widget");
        assertThat(found.get().getTotalAmount()).isEqualByComparingTo("19.98");
    }

    @Test
    void findByUserId_shouldReturnUsersOrders() {
        persistOrder();
        orderRepository.flush();

        Page<Order> page = orderRepository.findByUserId(user.getId(), PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent().get(0).getUser().getId()).isEqualTo(user.getId());
    }
}
