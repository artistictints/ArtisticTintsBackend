package com.example.ecommerce.dto;

import com.example.ecommerce.entity.Address;
import java.math.BigDecimal;

public record AddressResponse(
        Long id,
        String label,
        String recipientName,
        String phone,
        String addressLine1,
        String addressLine2,
        String city,
        String state,
        String pincode,
        String country,
        BigDecimal shippingCharge) {

    public static AddressResponse from(Address address, BigDecimal shippingCharge) {
        return new AddressResponse(
                address.getId(),
                address.getLabel().name(),
                address.getRecipientName(),
                address.getPhone(),
                address.getAddressLine1(),
                address.getAddressLine2() == null ? "" : address.getAddressLine2(),
                address.getCity(),
                address.getState(),
                address.getPincode(),
                address.getCountry(),
                shippingCharge);
    }
}
