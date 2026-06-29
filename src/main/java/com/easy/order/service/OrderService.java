package com.easy.order.service;

import com.easy.order.dto.request.CreateOrderRequest;
import com.easy.order.dto.response.OrderResponse;
import com.easy.order.dto.response.OrderStatusResponse;
import com.easy.order.dto.response.PagedResponse;
import com.easy.order.entity.OrderStatus;
import org.springframework.data.domain.Pageable;

public interface OrderService {

    OrderResponse create(CreateOrderRequest request, String authenticatedEmail);

    OrderResponse getById(Long id, String authenticatedEmail);

    OrderStatusResponse getStatus(Long id, String authenticatedEmail);

    PagedResponse<OrderResponse> list(Pageable pageable, String authenticatedEmail, OrderStatus status);

    OrderResponse cancel(Long id, String authenticatedEmail);
}
