package com.example.ecommerce.dto;

/**
 * Response for beginning a registration. The one-time code itself is never
 * included; only an opaque reference, the masked destination, and the channel
 * that delivered the code are returned.
 *
 * <p>{@code verificationChannel} is {@code EMAIL}, {@code SMS}, or
 * {@code NONE}. It is {@code NONE} when no provider is configured and the
 * account is created immediately.</p>
 */
public record RegistrationInitiationResponse(
        String registrationId,
        String maskedPhone,
        long expiresInSeconds,
        boolean verificationRequired,
        String verificationChannel,
        String maskedEmail
) {
}
