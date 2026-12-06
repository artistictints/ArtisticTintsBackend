package com.example.ecommerce.dto;

import java.math.BigDecimal;
import java.util.List;

public record CartLineResponse(
        Long cartItemId,
        Long productId,
        String productName,
        BigDecimal unitPrice,
        int quantity,
        BigDecimal lineTotal,
        List<String> imageUrls) {
}
