package com.easy.order.service.impl;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
public class PaymentAsyncProcessor {

    private final PaymentProcessingService paymentProcessingService;

    public PaymentAsyncProcessor(PaymentProcessingService paymentProcessingService) {
        this.paymentProcessingService = paymentProcessingService;
    }

    @Async("taskExecutor")
    public void processAsync(Long paymentId) {
        paymentProcessingService.process(paymentId);
    }
}
