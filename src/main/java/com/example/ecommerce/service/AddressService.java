package com.example.ecommerce.service;

import com.example.ecommerce.dto.AddressRequest;
import com.example.ecommerce.dto.AddressResponse;
import com.example.ecommerce.entity.Address;
import com.example.ecommerce.entity.AddressLabel;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.repository.AddressRepository;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AddressService {
    private final AddressRepository addressRepository;
    private final ShippingService shippingService;

    public AddressService(AddressRepository addressRepository, ShippingService shippingService) {
        this.addressRepository = addressRepository;
        this.shippingService = shippingService;
    }

    @Transactional(readOnly = true)
    public List<AddressResponse> list(User user) {
        return addressRepository.findAllByUserIdOrderByIdAsc(user.getId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public AddressResponse create(User user, AddressRequest request) {
        ValidatedAddress values = validate(request);
        Address address = new Address(
                user,
                values.label(),
                values.recipientName(),
                values.phone(),
                values.addressLine1(),
                values.addressLine2(),
                values.city(),
                values.state(),
                values.pincode());
        return toResponse(addressRepository.save(address));
    }

    @Transactional
    public AddressResponse update(User user, Long addressId, AddressRequest request) {
        Address address = findOwned(user, addressId);
        ValidatedAddress values = validate(request);
        address.apply(
                values.label(),
                values.recipientName(),
                values.phone(),
                values.addressLine1(),
                values.addressLine2(),
                values.city(),
                values.state(),
                values.pincode());
        return toResponse(addressRepository.save(address));
    }

    @Transactional
    public void delete(User user, Long addressId) {
        Address address = findOwned(user, addressId);
        addressRepository.delete(address);
    }

    public Address findOwned(User user, Long addressId) {
        if (addressId == null) {
            throw new AddressException(HttpStatus.BAD_REQUEST, "Select a delivery address.");
        }
        return addressRepository.findByIdAndUserId(addressId, user.getId())
                .orElseThrow(() -> new AddressException(HttpStatus.NOT_FOUND, "Address not found"));
    }

    private AddressResponse toResponse(Address address) {
        BigDecimal shippingCharge;
        try {
            shippingCharge = shippingService.calculateCharge(address.getPincode());
        } catch (IllegalArgumentException exception) {
            shippingCharge = BigDecimal.ZERO;
        }
        return AddressResponse.from(address, shippingCharge);
    }

    private ValidatedAddress validate(AddressRequest request) {
        if (request == null) {
            throw new AddressException(HttpStatus.BAD_REQUEST, "Address details are required.");
        }

        AddressLabel label;
        try {
            label = AddressLabel.valueOf(required(request.label(), "Label").toUpperCase());
        } catch (IllegalArgumentException exception) {
            throw new AddressException(HttpStatus.BAD_REQUEST, "Label must be Home, Work, or Office.");
        }

        String recipientName = required(request.recipientName(), "Recipient name");
        String phone = required(request.phone(), "Phone number");
        if (!phone.matches("[0-9+\\-\\s]{7,20}")) {
            throw new AddressException(HttpStatus.BAD_REQUEST, "Enter a valid phone number.");
        }

        String addressLine1 = required(request.addressLine1(), "Address line 1");
        String addressLine2 = request.addressLine2() == null ? "" : request.addressLine2().trim();
        String city = required(request.city(), "City");
        String state = required(request.state(), "State");
        String pincode = required(request.pincode(), "PIN code");
        try {
            shippingService.calculateCharge(pincode);
        } catch (IllegalArgumentException exception) {
            throw new AddressException(HttpStatus.BAD_REQUEST, exception.getMessage());
        }

        return new ValidatedAddress(label, recipientName, phone, addressLine1,
                addressLine2, city, state, pincode);
    }

    private String required(String value, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            throw new AddressException(HttpStatus.BAD_REQUEST, fieldName + " is required.");
        }
        return value.trim();
    }

    private record ValidatedAddress(AddressLabel label, String recipientName, String phone,
                                    String addressLine1, String addressLine2, String city,
                                    String state, String pincode) {
    }
}
