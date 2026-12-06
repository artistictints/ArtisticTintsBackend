package com.example.ecommerce.dto;

public record CartItemResponse(Long id, Long productId, String productName, int quantity) {
}
