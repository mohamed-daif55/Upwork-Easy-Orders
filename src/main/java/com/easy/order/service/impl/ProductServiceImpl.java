package com.easy.order.service.impl;

import com.easy.order.audit.AuditChangeSet;
import com.easy.order.dto.request.CreateProductRequest;
import com.easy.order.dto.response.PagedResponse;
import com.easy.order.dto.response.ProductResponse;
import com.easy.order.dto.request.UpdateProductRequest;
import com.easy.order.exception.DuplicateResourceException;
import com.easy.order.exception.ResourceNotFoundException;
import com.easy.order.entity.AuditAction;
import com.easy.order.entity.Inventory;
import com.easy.order.entity.Product;
import com.easy.order.mapper.ProductMapper;
import com.easy.order.repository.InventoryRepository;
import com.easy.order.repository.ProductRepository;
import com.easy.order.service.AuditLogService;
import com.easy.order.service.ProductService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;
    private final AuditLogService auditLogService;
    private final ProductMapper productMapper;

    public ProductServiceImpl(
            ProductRepository productRepository,
            InventoryRepository inventoryRepository,
            AuditLogService auditLogService,
            ProductMapper productMapper
    ) {
        this.productRepository = productRepository;
        this.auditLogService = auditLogService;
        this.productMapper = productMapper;
    }

    @Override
    @Transactional
    public ProductResponse create(CreateProductRequest request, String actorEmail) {
        if (productRepository.existsBySku(request.sku())) {
            throw new DuplicateResourceException("SKU already exists: " + request.sku());
        }

        Product product = new Product();
        product.setName(request.name());
        product.setDescription(request.description());
        product.setSku(request.sku());
        product.setPrice(request.price());
        product.setCategory(request.category());
        product.setActive(true);

        Inventory inventory = new Inventory();
        inventory.setProduct(product);
        inventory.setQuantity(request.initialQuantity());
        inventory.setReservedQuantity(0);
        product.setInventory(inventory);

        Product saved = productRepository.save(product);
        auditLogService.log("PRODUCT", saved.getId(), AuditAction.PRODUCT_CREATED, actorEmail,
                null, saved.getSku(), "Product created: " + saved.getName(),
                UUID.randomUUID().toString());
        return productMapper.toResponse(saved, saved.getInventory());
    }

    @Override
    @Transactional(readOnly = true)
    public ProductResponse getById(Long id) {
        Product product = productRepository.findByIdWithInventory(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + id));
        return productMapper.toResponse(product, product.getInventory());
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<ProductResponse> list(Pageable pageable, String category) {
        String categoryFilter = (category != null && !category.isBlank()) ? category : null;
        Page<Product> page = productRepository.findAllWithInventory(categoryFilter, pageable);
        Page<ProductResponse> responsePage = page.map(p -> productMapper.toResponse(p, p.getInventory()));
        return PagedResponse.from(responsePage);
    }

    @Override
    @Transactional
    public ProductResponse update(Long id, UpdateProductRequest request, String actorEmail) {
        Product product = productRepository.findByIdWithInventory(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + id));

        AuditChangeSet changes = new AuditChangeSet();

        if (request.name() != null && !request.name().isBlank()) {
            changes.compare("name", product.getName(), request.name());
            product.setName(request.name());
        }
        if (request.description() != null) {
            changes.compare("description", product.getDescription(), request.description());
            product.setDescription(request.description());
        }
        if (request.price() != null) {
            changes.compare("price", product.getPrice(), request.price());
            product.setPrice(request.price());
        }
        if (request.category() != null) {
            changes.compare("category", product.getCategory(), request.category());
            product.setCategory(request.category());
        }
        if (request.active() != null) {
            changes.compare("active", product.isActive(), request.active());
            product.setActive(request.active());
        }

        Product updated = productRepository.save(product);

        String correlationId = UUID.randomUUID().toString();
        for (AuditChangeSet.FieldChange change : changes.changes()) {
            auditLogService.log("PRODUCT", id, AuditAction.PRODUCT_UPDATED, actorEmail,
                    change.oldValue(), change.newValue(),
                    "Field '" + change.field() + "' changed", correlationId);
        }

        return productMapper.toResponse(updated, updated.getInventory());
    }
}
