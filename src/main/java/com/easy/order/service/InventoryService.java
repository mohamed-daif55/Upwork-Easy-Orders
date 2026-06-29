package com.easy.order.service;

import com.easy.order.dto.response.InventoryResponse;

public interface InventoryService {

    InventoryResponse getByProductId(Long productId);

    void reserve(Long productId, int quantity);

    void release(Long productId, int quantity);

    void fulfill(Long productId, int quantity);
}
