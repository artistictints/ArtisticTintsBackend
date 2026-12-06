package com.example.ecommerce.auth;

import java.time.Instant;

/**
 * A registration waiting for its SMS one-time code.
 *
 * <p>The plain-text code is deliberately absent. Only a salted hash is held,
 * alongside the already-encoded password, and everything is kept in memory for
 * the short verification window.</p>
 */
public record PendingRegistration(
        String registrationId,
        String username,
        String email,
        String phone,
        String encodedPassword,
        byte[] salt,
        byte[] otpHash,
        Instant expiresAt
) {
}
