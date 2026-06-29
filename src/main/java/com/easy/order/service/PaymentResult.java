package com.easy.order.service;

public record PaymentResult(boolean success, String transactionRef, String failureReason) {

    public static PaymentResult succeeded(String transactionRef) {
        return new PaymentResult(true, transactionRef, null);
    }

    public static PaymentResult failed(String failureReason) {
        return new PaymentResult(false, null, failureReason);
    }
}
