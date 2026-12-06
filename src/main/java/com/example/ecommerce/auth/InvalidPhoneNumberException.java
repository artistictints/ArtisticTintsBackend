package com.example.ecommerce.auth;

/** Raised when the phone number cannot be normalised to an E.164 dial string. */
public class InvalidPhoneNumberException extends RuntimeException {
    public InvalidPhoneNumberException() {
        super("Enter a valid phone number with 10 to 15 digits");
    }
}
