package com.example.ecommerce.dto;

import com.example.ecommerce.entity.FulfillmentStatus;
import com.example.ecommerce.entity.OrderStatus;
import com.example.ecommerce.entity.PaymentMethod;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record AdminOrderOverviewResponse(
        List<OrderEntry> received,
        List<OrderEntry> delivered,
        List<OrderEntry> unsuccessful) {

    public record OrderEntry(
            Long id,
            LocalDateTime date,
            OrderStatus status,
            FulfillmentStatus fulfillmentStatus,
            BigDecimal totalAmount,
            BigDecimal subtotalAmount,
            BigDecimal discountAmount,
            String discountCode,
            String currency,
            String razorpayOrderId,
            String razorpayPaymentId,
            PaymentMethod paymentMethod,
            String upiReference,
            String upiScreenshotUrl,
            String paymentReviewNote,
            Customer customer,
            OrderHistoryResponse.DeliveryInfo delivery,
            List<OrderHistoryResponse.OrderHistoryItem> items) {
    }

    public record Customer(
            Long id,
            String username,
            String email) {
    }
}
