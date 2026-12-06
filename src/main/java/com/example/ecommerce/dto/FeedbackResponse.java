package com.example.ecommerce.dto;

import com.example.ecommerce.entity.Feedback;
import java.time.LocalDateTime;

public record FeedbackResponse(
        Long id,
        String name,
        String email,
        String message,
        String recipient,
        LocalDateTime createdAt) {

    public static FeedbackResponse from(Feedback feedback) {
        return new FeedbackResponse(
                feedback.getId(),
                feedback.getCustomerName(),
                feedback.getEmail(),
                feedback.getMessage(),
                feedback.getRecipient(),
                feedback.getCreatedAt());
    }
}
