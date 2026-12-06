package com.example.ecommerce.dto;

import java.math.BigDecimal;

public record DiscountValidationResponse(
        boolean valid,
        String code,
        BigDecimal discountAmount,
        BigDecimal minimumSubtotal,
        BigDecimal discountedSubtotal,
        String message) {
}
