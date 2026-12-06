package com.example.ecommerce.dto;

import java.math.BigDecimal;

public record DiscountValidationRequest(
        String code,
        BigDecimal subtotal) {
}
