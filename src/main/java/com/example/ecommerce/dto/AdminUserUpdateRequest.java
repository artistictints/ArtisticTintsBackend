package com.example.ecommerce.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AdminUserUpdateRequest(
        @NotBlank(message = "Username is required") @Size(max = 100) String username,
        @NotBlank(message = "Email is required") @Email(message = "Email must be valid") @Size(max = 254) String email,
        @NotBlank(message = "Role is required")
        @Pattern(regexp = "ADMIN|CUSTOMER", message = "Role must be ADMIN or CUSTOMER") String role) {
}
