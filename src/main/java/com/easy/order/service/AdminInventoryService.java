package com.easy.order.service;

import com.easy.order.dto.response.LowStockProductResponse;

import java.util.List;

public interface AdminInventoryService {

    List<LowStockProductResponse> lowStock();
}
