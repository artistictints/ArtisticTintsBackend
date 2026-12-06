package com.example.ecommerce.auth;

/**
 * Delivers a message to a phone number. Implementations must never log the
 * message body because it contains the one-time code.
 */
public interface SmsSender {
    void send(String phoneNumber, String message);

    /**
     * Whether this sender has enough configuration to deliver messages. When
     * it returns {@code false} the registration flow skips phone verification
     * instead of failing, so sign-ups keep working without an SMS provider.
     */
    default boolean isConfigured() {
        return true;
    }
}
