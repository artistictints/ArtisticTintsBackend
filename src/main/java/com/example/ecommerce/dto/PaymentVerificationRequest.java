package com.example.ecommerce.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;

public record PaymentVerificationRequest(
        @JsonProperty("razorpay_order_id") @NotBlank String orderId,
        @JsonProperty("razorpay_payment_id") @NotBlank String paymentId,
        @JsonProperty("razorpay_signature") @NotBlank String signature) {
}
