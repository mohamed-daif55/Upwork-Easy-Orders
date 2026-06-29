package com.easy.order.service.impl;

import com.easy.order.dto.request.CreateProductRequest;
import com.easy.order.dto.response.PagedResponse;
import com.easy.order.dto.response.ProductResponse;
import com.easy.order.dto.request.UpdateProductRequest;
import com.easy.order.entity.AuditAction;
import com.easy.order.exception.DuplicateResourceException;
import com.easy.order.exception.ResourceNotFoundException;
import com.easy.order.entity.Inventory;
import com.easy.order.entity.Product;
import com.easy.order.mapper.ProductMapper;
import com.easy.order.repository.InventoryRepository;
import com.easy.order.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceImplTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private InventoryRepository inventoryRepository;

    @Mock
    private com.easy.order.service.AuditLogService auditLogService;

    @Spy
    private ProductMapper productMapper = new ProductMapper();

    @InjectMocks
    private ProductServiceImpl productService;

    private static final String ACTOR_EMAIL = "admin@example.com";

    private Product product;
    private Inventory inventory;

    @BeforeEach
    void setUp() {
        product = new Product();
        product.setId(1L);
        product.setName("Widget");
        product.setDescription("A widget");
        product.setSku("SKU-001");
        product.setPrice(new BigDecimal("19.99"));
        product.setCategory("Electronics");
        product.setActive(true);
        product.setCreatedAt(Instant.now());
        product.setUpdatedAt(Instant.now());

        inventory = new Inventory();
        inventory.setId(1L);
        inventory.setProduct(product);
        inventory.setQuantity(100);
        inventory.setReservedQuantity(10);
        inventory.setUpdatedAt(Instant.now());
        product.setInventory(inventory);
    }

    @Test
    void create_shouldCreateProductAndInventory_whenSkuIsUnique() {
        CreateProductRequest request = new CreateProductRequest(
                "Widget", "A widget", "SKU-001", new BigDecimal("19.99"), "Electronics", 50
        );

        when(productRepository.existsBySku(request.sku())).thenReturn(false);
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> {
            Product p = invocation.getArgument(0);
            p.setId(1L);
            p.setCreatedAt(Instant.now());
            p.setUpdatedAt(Instant.now());
            if (p.getInventory() != null) {
                p.getInventory().setProduct(p);
            }
            return p;
        });

        ProductResponse response = productService.create(request, ACTOR_EMAIL);

        assertThat(response.sku()).isEqualTo("SKU-001");
        assertThat(response.availableQuantity()).isEqualTo(50);
        verify(productRepository).save(any(Product.class));
        verify(auditLogService).log(
                eq("PRODUCT"), eq(1L), eq(AuditAction.PRODUCT_CREATED), eq(ACTOR_EMAIL),
                isNull(), eq("SKU-001"), eq("Product created: Widget"), any()
        );
    }

    @Test
    void create_shouldThrow_whenSkuExists() {
        CreateProductRequest request = new CreateProductRequest(
                "Widget", null, "SKU-001", new BigDecimal("19.99"), null, 0
        );
        when(productRepository.existsBySku(request.sku())).thenReturn(true);

        assertThatThrownBy(() -> productService.create(request, ACTOR_EMAIL))
                .isInstanceOf(DuplicateResourceException.class);

        verify(productRepository, never()).save(any(Product.class));
    }

    @Test
    void getById_shouldReturnProduct_whenFound() {
        when(productRepository.findByIdWithInventory(1L)).thenReturn(Optional.of(product));

        ProductResponse response = productService.getById(1L);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.availableQuantity()).isEqualTo(90);
    }

    @Test
    void getById_shouldThrow_whenNotFound() {
        when(productRepository.findByIdWithInventory(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.getById(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void list_shouldReturnPagedProducts() {
        Pageable pageable = PageRequest.of(0, 20);
        Page<Product> page = new PageImpl<>(List.of(product), pageable, 1);
        when(productRepository.findAllWithInventory(eq(null), eq(pageable))).thenReturn(page);

        PagedResponse<ProductResponse> response = productService.list(pageable, null);

        assertThat(response.content()).hasSize(1);
        assertThat(response.totalElements()).isEqualTo(1);
        assertThat(response.content().get(0).availableQuantity()).isEqualTo(90);
    }

    @Test
    void update_shouldUpdateProductFields() {
        UpdateProductRequest request = new UpdateProductRequest("Updated Widget", "New desc", new BigDecimal("29.99"), "Gadgets", false);
        when(productRepository.findByIdWithInventory(1L)).thenReturn(Optional.of(product));
        when(productRepository.save(product)).thenReturn(product);

        ProductResponse response = productService.update(1L, request, ACTOR_EMAIL);

        assertThat(response.name()).isEqualTo("Updated Widget");
        assertThat(response.price()).isEqualByComparingTo("29.99");
        assertThat(response.active()).isFalse();
        verify(auditLogService, times(5)).log(
                eq("PRODUCT"), eq(1L), eq(AuditAction.PRODUCT_UPDATED), eq(ACTOR_EMAIL),
                any(), any(), any(), any()
        );
    }

    @Test
    void update_shouldNotLogAudit_whenNoFieldsChanged() {
        UpdateProductRequest request = new UpdateProductRequest(
                "Widget", "A widget", new BigDecimal("19.99"), "Electronics", true
        );
        when(productRepository.findByIdWithInventory(1L)).thenReturn(Optional.of(product));
        when(productRepository.save(product)).thenReturn(product);

        productService.update(1L, request, ACTOR_EMAIL);

        verify(auditLogService, never()).log(
                eq("PRODUCT"), eq(1L), eq(AuditAction.PRODUCT_UPDATED), any(),
                any(), any(), any(), any()
        );
    }

    @Test
    void update_shouldLogOnlyChangedFields() {
        UpdateProductRequest request = new UpdateProductRequest(null, null, new BigDecimal("24.99"), null, null);
        when(productRepository.findByIdWithInventory(1L)).thenReturn(Optional.of(product));
        when(productRepository.save(product)).thenReturn(product);

        productService.update(1L, request, ACTOR_EMAIL);

        verify(auditLogService, times(1)).log(
                eq("PRODUCT"), eq(1L), eq(AuditAction.PRODUCT_UPDATED), eq(ACTOR_EMAIL),
                eq("19.99"), eq("24.99"), eq("Field 'price' changed"), any()
        );
    }
}
