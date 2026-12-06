package com.example.ecommerce.dto;

public record AddressRequest(
        String label,
        String recipientName,
        String phone,
        String addressLine1,
        String addressLine2,
        String city,
        String state,
        String pincode) {
}
