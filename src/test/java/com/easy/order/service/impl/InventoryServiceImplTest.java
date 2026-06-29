package com.easy.order.service.impl;

import com.easy.order.dto.response.InventoryResponse;
import com.easy.order.exception.ResourceNotFoundException;
import com.easy.order.entity.Inventory;
import com.easy.order.entity.Product;
import com.easy.order.event.DomainEventPublisher;
import com.easy.order.mapper.InventoryMapper;
import com.easy.order.repository.InventoryRepository;
import com.easy.order.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventoryServiceImplTest {

    @Mock
    private InventoryRepository inventoryRepository;

    @Mock
    private ProductRepository productRepository;

    @Spy
    private InventoryMapper inventoryMapper = new InventoryMapper();

    @Mock
    private DomainEventPublisher domainEventPublisher;

    @InjectMocks
    private InventoryServiceImpl inventoryService;

    private Inventory inventory;

    @BeforeEach
    void setUp() {
        Product product = new Product();
        product.setId(1L);

        inventory = new Inventory();
        inventory.setId(1L);
        inventory.setProduct(product);
        inventory.setQuantity(100);
        inventory.setReservedQuantity(15);
        inventory.setUpdatedAt(Instant.now());
    }

    @Test
    void getByProductId_shouldReturnInventory_whenFound() {
        when(productRepository.existsById(1L)).thenReturn(true);
        when(inventoryRepository.findByProduct_Id(1L)).thenReturn(Optional.of(inventory));

        InventoryResponse response = inventoryService.getByProductId(1L);

        assertThat(response.productId()).isEqualTo(1L);
        assertThat(response.quantity()).isEqualTo(100);
        assertThat(response.reservedQuantity()).isEqualTo(15);
        assertThat(response.availableQuantity()).isEqualTo(85);
    }

    @Test
    void getByProductId_shouldThrow_whenProductNotFound() {
        when(productRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> inventoryService.getByProductId(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Product not found");
    }

    @Test
    void getByProductId_shouldThrow_whenInventoryNotFound() {
        when(productRepository.existsById(1L)).thenReturn(true);
        when(inventoryRepository.findByProduct_Id(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> inventoryService.getByProductId(1L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Inventory not found");
    }
}
