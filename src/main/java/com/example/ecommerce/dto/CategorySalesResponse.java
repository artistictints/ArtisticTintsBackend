package com.example.ecommerce.dto;

import java.math.BigDecimal;

public record CategorySalesResponse(
        String category,
        BigDecimal totalRevenue,
        long itemsSold) {
}
