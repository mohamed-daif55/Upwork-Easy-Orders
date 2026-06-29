package com.easy.order.mapper;

import com.easy.order.dto.response.InventoryResponse;
import com.easy.order.entity.Inventory;
import org.springframework.stereotype.Component;

@Component
public class InventoryMapper {

    public InventoryResponse toResponse(Long productId, Inventory inventory) {
        return new InventoryResponse(
                productId,
                inventory.getQuantity(),
                inventory.getReservedQuantity(),
                inventory.getAvailableQuantity(),
                inventory.getUpdatedAt()
        );
    }
}
