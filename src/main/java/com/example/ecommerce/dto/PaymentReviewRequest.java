package com.example.ecommerce.dto;

import jakarta.validation.constraints.Size;

public record PaymentReviewRequest(@Size(max = 500) String note) {
}
