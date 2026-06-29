package com.easy.order.service.impl;

import com.easy.order.config.InventoryProperties;
import com.easy.order.dto.response.LowStockProductResponse;
import com.easy.order.mapper.ProductMapper;
import com.easy.order.repository.ProductRepository;
import com.easy.order.service.AdminInventoryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AdminInventoryServiceImpl implements AdminInventoryService {

    private final ProductRepository productRepository;
    private final InventoryProperties inventoryProperties;
    private final ProductMapper productMapper;

    public AdminInventoryServiceImpl(
            ProductRepository productRepository,
            InventoryProperties inventoryProperties,
            ProductMapper productMapper
    ) {
        this.productRepository = productRepository;
        this.inventoryProperties = inventoryProperties;
        this.productMapper = productMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LowStockProductResponse> lowStock() {
        return productRepository.findLowStock(inventoryProperties.getLowStockThreshold()).stream()
                .map(productMapper::toLowStockResponse)
                .toList();
    }
}
