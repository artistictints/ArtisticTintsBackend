package com.example.ecommerce.auth;

/**
 * Delivers a message to a phone number. Implementations must never log the
 * message body because it contains the one-time code.
 */
public interface SmsSender {
    void send(String phoneNumber, String message);
}
