package com.example.ecommerce.dto;

import jakarta.validation.constraints.Size;

public record CheckoutRequest(
        Long addressId,
        @Size(max = 40) String discountCode) {
}
