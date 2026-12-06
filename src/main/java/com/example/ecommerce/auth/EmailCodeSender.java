package com.example.ecommerce.auth;

/**
 * Delivers a one-time registration code by email.
 *
 * <p>Implementations must never log the message body because it contains the
 * code. When {@link #isConfigured()} returns {@code false} the registration
 * flow skips email verification instead of failing.</p>
 */
public interface EmailCodeSender {
    boolean isConfigured();

    void send(String emailAddress, String subject, String message);
}
