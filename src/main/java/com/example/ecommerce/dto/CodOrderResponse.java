package com.example.ecommerce.dto;

import java.math.BigDecimal;

public record CodOrderResponse(
        String orderId,
        BigDecimal total,
        String currency,
        String status) {
}
