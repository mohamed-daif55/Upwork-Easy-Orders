package com.easy.order.service;

import com.easy.order.dto.response.OrderResponse;
import com.easy.order.dto.response.PagedResponse;
import com.easy.order.dto.request.UpdateOrderStatusRequest;
import com.easy.order.entity.OrderStatus;
import org.springframework.data.domain.Pageable;

public interface AdminOrderService {

    PagedResponse<OrderResponse> listAll(Pageable pageable, OrderStatus status);

    OrderResponse updateStatus(Long orderId, UpdateOrderStatusRequest request, String adminEmail);
}
