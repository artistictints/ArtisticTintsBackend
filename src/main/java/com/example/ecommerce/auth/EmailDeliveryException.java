package com.example.ecommerce.auth;

/**
 * Raised when the email provider is not configured or rejects the message.
 * Messages stay generic so no verification details leak back to the caller.
 */
public class EmailDeliveryException extends RuntimeException {
    public EmailDeliveryException(String message) {
        super(message);
    }
}
