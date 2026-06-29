package com.easy.order.service;

import com.easy.order.dto.request.CreateProductRequest;
import com.easy.order.dto.response.PagedResponse;
import com.easy.order.dto.response.ProductResponse;
import com.easy.order.dto.request.UpdateProductRequest;
import org.springframework.data.domain.Pageable;

public interface ProductService {

    ProductResponse create(CreateProductRequest request, String actorEmail);

    ProductResponse getById(Long id);

    PagedResponse<ProductResponse> list(Pageable pageable, String category);

    ProductResponse update(Long id, UpdateProductRequest request, String actorEmail);
}
