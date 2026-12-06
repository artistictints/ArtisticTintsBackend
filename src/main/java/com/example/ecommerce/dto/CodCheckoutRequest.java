package com.example.ecommerce.dto;

import jakarta.validation.constraints.Size;

public record CodCheckoutRequest(
        Long addressId,
        Long productId,
        @Size(max = 40) String discountCode) {
}
