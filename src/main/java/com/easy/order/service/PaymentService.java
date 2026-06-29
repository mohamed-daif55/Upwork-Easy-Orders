package com.easy.order.service;

import com.easy.order.dto.request.CreatePaymentRequest;
import com.easy.order.dto.response.PaymentResponse;

public interface PaymentService {

    PaymentResponse initiatePayment(Long orderId, CreatePaymentRequest request, String authenticatedEmail);

    PaymentResponse getById(Long orderId, Long paymentId, String authenticatedEmail);
}
