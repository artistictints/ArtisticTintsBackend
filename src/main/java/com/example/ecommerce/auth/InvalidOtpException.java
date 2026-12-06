package com.example.ecommerce.auth;

/** Raised when a registration code is wrong, expired, or no longer pending. */
public class InvalidOtpException extends RuntimeException {
    public InvalidOtpException(String message) {
        super(message);
    }
}
