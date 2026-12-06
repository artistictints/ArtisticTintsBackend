package com.example.ecommerce.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CartRemoveRequest(@NotNull @Positive Long productId) {
}
