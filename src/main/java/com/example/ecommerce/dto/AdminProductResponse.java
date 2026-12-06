package com.example.ecommerce.dto;

import java.math.BigDecimal;
import java.util.List;

public record AdminProductResponse(
        Long id,
        String name,
        String description,
        BigDecimal price,
        int stock,
        Long categoryId,
        String categoryName,
        List<String> imageUrls) {
}
