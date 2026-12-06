package com.example.ecommerce.dto;

import java.math.BigDecimal;

public record UpiOrderResponse(
        String orderId,
        BigDecimal total,
        long amount,
        String currency,
        String upiReference) {
}
