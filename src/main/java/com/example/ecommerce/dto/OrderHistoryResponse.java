package com.example.ecommerce.dto;

import com.example.ecommerce.entity.FulfillmentStatus;
import com.example.ecommerce.entity.OrderStatus;
import com.example.ecommerce.entity.PaymentMethod;
import com.example.ecommerce.entity.PurchaseOrder;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record OrderHistoryResponse(String username, List<OrderHistoryEntry> orders) {
    public record OrderHistoryEntry(
            Long id,
            LocalDateTime date,
            BigDecimal totalAmount,
            BigDecimal subtotalAmount,
            BigDecimal discountAmount,
            String discountCode,
            OrderStatus status,
            PaymentMethod paymentMethod,
            FulfillmentStatus fulfillmentStatus,
            String upiReference,
            String upiScreenshotUrl,
            String paymentReviewNote,
            DeliveryInfo delivery,
            List<OrderHistoryItem> items) {
    }

    public record OrderHistoryItem(
            String productName,
            String description,
            String imageUrl,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal lineTotal) {
    }

    public record DeliveryInfo(
            String label,
            String recipientName,
            String phone,
            String addressLine1,
            String addressLine2,
            String city,
            String state,
            String pincode,
            String country,
            BigDecimal shippingAmount,
            LocalDate earliestDeliveryDate,
            LocalDate latestDeliveryDate) {

        public static DeliveryInfo from(PurchaseOrder order) {
            if (order.getDeliveryPincode() == null) {
                return null;
            }
            return new DeliveryInfo(
                    order.getDeliveryLabel(),
                    order.getDeliveryRecipient(),
                    order.getDeliveryPhone(),
                    order.getDeliveryLine1(),
                    order.getDeliveryLine2(),
                    order.getDeliveryCity(),
                    order.getDeliveryState(),
                    order.getDeliveryPincode(),
                    order.getDeliveryCountry(),
                    order.getShippingAmount(),
                    order.getDeliveryMinDate(),
                    order.getDeliveryMaxDate());
        }
    }
}
