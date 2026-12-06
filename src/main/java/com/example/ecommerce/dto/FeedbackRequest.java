package com.example.ecommerce.dto;

public record FeedbackRequest(
        String name,
        String email,
        String message) {
}
