package com.example.ecommerce.controller;

import com.example.ecommerce.dto.AddressRequest;
import com.example.ecommerce.dto.AddressResponse;
import com.example.ecommerce.dto.ApiErrorResponse;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.filter.AuthenticationFilter;
import com.example.ecommerce.service.AddressException;
import com.example.ecommerce.service.AddressService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/addresses")
public class AddressController {
    private final AddressService addressService;

    public AddressController(AddressService addressService) {
        this.addressService = addressService;
    }

    @GetMapping
    public List<AddressResponse> list(
            @RequestAttribute(AuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE) User user) {
        return addressService.list(user);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AddressResponse create(
            @RequestBody AddressRequest request,
            @RequestAttribute(AuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE) User user) {
        return addressService.create(user, request);
    }

    @PutMapping("/{id}")
    public AddressResponse update(
            @PathVariable Long id,
            @RequestBody AddressRequest request,
            @RequestAttribute(AuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE) User user) {
        return addressService.update(user, id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @PathVariable Long id,
            @RequestAttribute(AuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE) User user) {
        addressService.delete(user, id);
    }

    @ExceptionHandler(AddressException.class)
    public ResponseEntity<ApiErrorResponse> handleAddressError(AddressException exception) {
        return ResponseEntity.status(exception.getStatus())
                .body(new ApiErrorResponse(exception.getMessage()));
    }
}
