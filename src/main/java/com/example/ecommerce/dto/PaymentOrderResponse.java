package com.example.ecommerce.dto;

public record PaymentOrderResponse(
        String keyId,
        String orderId,
        long amount,
        String currency,
        String customerName,
        String customerEmail,
        boolean autoCompleted) {
}
