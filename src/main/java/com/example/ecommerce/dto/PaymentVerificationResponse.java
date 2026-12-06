package com.example.ecommerce.dto;

public record PaymentVerificationResponse(String status, String message, String orderId) {
}
