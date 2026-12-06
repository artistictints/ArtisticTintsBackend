package com.example.ecommerce.adminservices;

public class AdminAccessDeniedException extends RuntimeException {
    public AdminAccessDeniedException() {
        super("Access denied");
    }
}
