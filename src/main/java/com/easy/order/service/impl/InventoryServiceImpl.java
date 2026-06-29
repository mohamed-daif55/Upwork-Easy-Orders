package com.easy.order.service.impl;

import com.easy.order.dto.response.InventoryResponse;
import com.easy.order.exception.InsufficientStockException;
import com.easy.order.exception.ResourceNotFoundException;
import com.easy.order.entity.Inventory;
import com.easy.order.event.DomainEventPublisher;
import com.easy.order.event.InventoryUpdatedEvent;
import com.easy.order.mapper.InventoryMapper;
import com.easy.order.repository.InventoryRepository;
import com.easy.order.repository.ProductRepository;
import com.easy.order.service.InventoryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryServiceImpl implements InventoryService {

    private final InventoryRepository inventoryRepository;
    private final ProductRepository productRepository;
    private final InventoryMapper inventoryMapper;
    private final DomainEventPublisher domainEventPublisher;

    public InventoryServiceImpl(
            InventoryRepository inventoryRepository,
            ProductRepository productRepository,
            InventoryMapper inventoryMapper,
            DomainEventPublisher domainEventPublisher
    ) {
        this.inventoryRepository = inventoryRepository;
        this.productRepository = productRepository;
        this.inventoryMapper = inventoryMapper;
        this.domainEventPublisher = domainEventPublisher;
    }

    @Override
    @Transactional(readOnly = true)
    public InventoryResponse getByProductId(Long productId) {
        if (!productRepository.existsById(productId)) {
            throw new ResourceNotFoundException("Product not found with id: " + productId);
        }

        Inventory inventory = inventoryRepository.findByProduct_Id(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory not found for product id: " + productId));

        return inventoryMapper.toResponse(productId, inventory);
    }

    @Override
    @Transactional
    public void reserve(Long productId, int quantity) {
        int updated = inventoryRepository.reserve(productId, quantity);
        if (updated == 0) {
            throw new InsufficientStockException("Insufficient stock to reserve for product id: " + productId);
        }
        publishInventoryUpdate(productId);
    }

    @Override
    @Transactional
    public void release(Long productId, int quantity) {
        inventoryRepository.release(productId, quantity);
        publishInventoryUpdate(productId);
    }

    @Override
    @Transactional
    public void fulfill(Long productId, int quantity) {
        int updated = inventoryRepository.fulfill(productId, quantity);
        if (updated == 0) {
            throw new IllegalStateException("Unable to fulfill inventory for product id: " + productId);
        }
        publishInventoryUpdate(productId);
    }

    private void publishInventoryUpdate(Long productId) {
        Inventory inventory = inventoryRepository.findByProduct_Id(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory not found for product id: " + productId));
        domainEventPublisher.publishAfterCommit(new InventoryUpdatedEvent(
                productId,
                inventory.getQuantity(),
                inventory.getReservedQuantity(),
                inventory.getAvailableQuantity()
        ));
    }
}
