package com.example.ecommerce.service;

import org.springframework.http.HttpStatus;

public class AddressException extends RuntimeException {
    private final HttpStatus status;

    public AddressException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
