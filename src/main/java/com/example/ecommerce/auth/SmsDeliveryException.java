package com.example.ecommerce.auth;

/**
 * Raised when the SMS provider is not configured or rejects the message.
 * Messages stay generic so no verification details leak back to the caller.
 */
public class SmsDeliveryException extends RuntimeException {
    public SmsDeliveryException(String message) {
        super(message);
    }
}
