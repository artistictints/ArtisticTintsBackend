package com.example.ecommerce.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record ProductWriteRequest(
        @NotBlank(message = "Product name is required") @Size(max = 160) String name,
        @NotBlank(message = "Description is required") @Size(max = 500) String description,
        @NotNull(message = "Price is required")
        @DecimalMin(value = "0.00", inclusive = false, message = "Price must be greater than zero") BigDecimal price,
        @NotNull(message = "Stock is required") @Min(value = 0, message = "Stock cannot be negative") Integer stock,
        @NotNull(message = "Category is required") Long categoryId,
        @NotBlank(message = "Image link is required") @Size(max = 2048)
        @Pattern(regexp = "^https?://\\S+$", message = "Image link must be a public http:// or https:// URL")
        String imageUrl) {
}
