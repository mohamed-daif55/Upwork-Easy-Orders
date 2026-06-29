package com.easy.order.service.impl;

import com.easy.order.entity.Payment;
import com.easy.order.entity.PaymentMethod;
import com.easy.order.service.PaymentGateway;
import com.easy.order.service.PaymentResult;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class SimulatedPaymentGateway implements PaymentGateway {

    @Override
    public PaymentResult charge(Payment payment) {
        if (payment.getPaymentMethod() == PaymentMethod.CARD
                && payment.getIdempotencyKey().contains("decline")) {
            return PaymentResult.failed("Card declined by issuer");
        }
        return PaymentResult.succeeded("TXN-" + UUID.randomUUID());
    }
}
