package com.example.ecommerce.dto;

/**
 * Response for beginning a registration. The one-time code itself is never
 * included; only an opaque reference and the masked phone number are returned.
 */
public record RegistrationInitiationResponse(
        String registrationId,
        String maskedPhone,
        long expiresInSeconds,
        boolean verificationRequired
) {
}
