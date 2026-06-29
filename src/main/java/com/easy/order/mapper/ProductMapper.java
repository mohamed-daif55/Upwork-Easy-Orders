package com.easy.order.mapper;

import com.easy.order.dto.response.LowStockProductResponse;
import com.easy.order.dto.response.ProductResponse;
import com.easy.order.entity.Inventory;
import com.easy.order.entity.Product;
import org.springframework.stereotype.Component;

@Component
public class ProductMapper {

    public ProductResponse toResponse(Product product, Inventory inventory) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getDescription(),
                product.getSku(),
                product.getPrice(),
                product.getCategory(),
                product.isActive(),
                inventory.getAvailableQuantity(),
                product.getCreatedAt(),
                product.getUpdatedAt()
        );
    }

    public LowStockProductResponse toLowStockResponse(Product product) {
        Inventory inventory = product.getInventory();
        return new LowStockProductResponse(
                product.getId(),
                product.getName(),
                product.getSku(),
                inventory.getQuantity(),
                inventory.getReservedQuantity(),
                inventory.getAvailableQuantity()
        );
    }
}
