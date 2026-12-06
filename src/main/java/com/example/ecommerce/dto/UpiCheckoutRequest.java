package com.example.ecommerce.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpiCheckoutRequest(
        Long addressId,
        Long productId,
        @NotBlank @Size(max = 80) String upiReference,
        @Size(max = 40) String discountCode) {
}
