package com.easy.order.service;

import com.easy.order.entity.Payment;

public interface PaymentGateway {

    PaymentResult charge(Payment payment);
}
