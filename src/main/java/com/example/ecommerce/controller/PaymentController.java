package com.example.ecommerce.controller;

import com.example.ecommerce.dto.CheckoutRequest;
import com.example.ecommerce.dto.CodCheckoutRequest;
import com.example.ecommerce.dto.CodOrderResponse;
import com.example.ecommerce.dto.DirectCheckoutRequest;
import com.example.ecommerce.dto.DiscountValidationRequest;
import com.example.ecommerce.dto.DiscountValidationResponse;
import com.example.ecommerce.dto.PaymentOrderResponse;
import com.example.ecommerce.dto.ApiErrorResponse;
import com.example.ecommerce.dto.PaymentVerificationRequest;
import com.example.ecommerce.dto.PaymentVerificationResponse;
import com.example.ecommerce.dto.UpiCheckoutRequest;
import com.example.ecommerce.dto.UpiOrderResponse;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.filter.AuthenticationFilter;
import com.example.ecommerce.service.AddressException;
import com.example.ecommerce.service.DiscountService;
import com.example.ecommerce.service.PaymentException;
import com.example.ecommerce.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/payment")
public class PaymentController {
    private final PaymentService paymentService;
    private final DiscountService discountService;

    public PaymentController(PaymentService paymentService, DiscountService discountService) {
        this.paymentService = paymentService;
        this.discountService = discountService;
    }

    @PostMapping("/create")
    public PaymentOrderResponse createOrder(
            @RequestBody CheckoutRequest request,
            @RequestAttribute(AuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE) User user) {
        return paymentService.createOrder(user, request.addressId(), request.discountCode());
    }

    @PostMapping("/create-product")
    public PaymentOrderResponse createProductOrder(
            @RequestBody DirectCheckoutRequest request,
            @RequestAttribute(AuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE) User user) {
        return paymentService.createProductOrder(user, request.productId(), request.addressId(),
                request.discountCode());
    }

    @PostMapping("/cod/create")
    public CodOrderResponse createCodOrder(
            @Valid @RequestBody CodCheckoutRequest request,
            @RequestAttribute(AuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE) User user) {
        return paymentService.createCodOrder(user, request);
    }

    @PostMapping("/discount")
    public DiscountValidationResponse validateDiscount(@RequestBody DiscountValidationRequest request) {
        return discountService.validate(request.code(), request.subtotal());
    }

    @PostMapping("/upi/create")
    public UpiOrderResponse createUpiOrder(
            @Valid @RequestBody UpiCheckoutRequest request,
            @RequestAttribute(AuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE) User user) {
        return paymentService.createUpiOrder(user, request);
    }

    @PostMapping(value = "/upi/{orderId}/screenshot", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Void> uploadUpiScreenshot(
            @PathVariable("orderId") String orderId,
            @RequestPart("file") MultipartFile file,
            @RequestAttribute(AuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE) User user) {
        paymentService.attachUpiScreenshot(user, orderId, file);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/verify")
    public ResponseEntity<PaymentVerificationResponse> verifyPayment(
            @Valid @RequestBody PaymentVerificationRequest request,
            @RequestAttribute(AuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE) User user) {
        PaymentVerificationResponse result = paymentService.verifyPayment(user, request);
        HttpStatus status = "SUCCESS".equals(result.status()) ? HttpStatus.OK : HttpStatus.BAD_REQUEST;
        return ResponseEntity.status(status).body(result);
    }

    @ExceptionHandler(PaymentException.class)
    public ResponseEntity<ApiErrorResponse> handlePaymentError(PaymentException exception) {
        return ResponseEntity.status(exception.getStatus())
                .body(new ApiErrorResponse(exception.getMessage()));
    }

    @ExceptionHandler(AddressException.class)
    public ResponseEntity<ApiErrorResponse> handleAddressError(AddressException exception) {
        return ResponseEntity.status(exception.getStatus())
                .body(new ApiErrorResponse(exception.getMessage()));
    }
}
