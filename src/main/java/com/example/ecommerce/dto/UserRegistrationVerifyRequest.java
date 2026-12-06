package com.example.ecommerce.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record UserRegistrationVerifyRequest(
        @NotBlank(message = "Registration reference is required") String registrationId,
        @NotBlank(message = "Verification code is required")
        @Pattern(regexp = "\\d{6}", message = "Enter the 6-digit verification code") String code
) {
}
