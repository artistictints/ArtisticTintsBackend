package com.example.ecommerce.dto;

import java.util.List;

public record ProductListResponse(String username, List<ProductResponse> products) {
}
