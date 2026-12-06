package com.example.ecommerce.service;

import com.example.ecommerce.dto.OrderHistoryResponse;
import com.example.ecommerce.dto.OrderHistoryResponse.OrderHistoryEntry;
import com.example.ecommerce.dto.OrderHistoryResponse.DeliveryInfo;
import com.example.ecommerce.dto.OrderHistoryResponse.OrderHistoryItem;
import com.example.ecommerce.entity.FulfillmentStatus;
import com.example.ecommerce.entity.OrderItem;
import com.example.ecommerce.entity.OrderStatus;
import com.example.ecommerce.entity.PurchaseOrder;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.repository.OrderItemRepository;
import com.example.ecommerce.repository.PurchaseOrderRepository;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final OrderItemRepository orderItemRepository;

    public OrderService(PurchaseOrderRepository purchaseOrderRepository,
                        OrderItemRepository orderItemRepository) {
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.orderItemRepository = orderItemRepository;
    }

    @Transactional(readOnly = true)
    public OrderHistoryResponse getOrders(User user) {
        List<PurchaseOrder> orders = purchaseOrderRepository
                .findAllByUser_IdOrderByCreatedAtDesc(user.getId());
        if (orders.isEmpty()) {
            return new OrderHistoryResponse(user.getUsername(), List.of());
        }

        List<Long> orderIds = orders.stream().map(PurchaseOrder::getId).toList();
        Map<Long, List<OrderItem>> itemsByOrder = orderItemRepository.findAllByOrder_IdIn(orderIds).stream()
                .collect(Collectors.groupingBy(item -> item.getOrder().getId()));

        List<OrderHistoryEntry> result = orders.stream()
                .map(order -> toResponse(order, itemsByOrder.getOrDefault(order.getId(), Collections.emptyList())))
                .toList();
        return new OrderHistoryResponse(user.getUsername(), result);
    }

    private OrderHistoryEntry toResponse(PurchaseOrder order, List<OrderItem> items) {
        List<OrderHistoryItem> itemResponses = items.stream().map(item -> {
            BigDecimal lineTotal = item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
            String imageUrl = item.getProduct().getImages().stream()
                    .map(image -> image.getImageUrl())
                    .findFirst()
                    .orElse(null);
            return new OrderHistoryItem(item.getProduct().getName(), item.getProduct().getDescription(),
                    imageUrl, item.getQuantity(), item.getUnitPrice(), lineTotal);
        }).toList();

        return new OrderHistoryEntry(order.getId(), order.getCreatedAt(), order.getTotal(),
                order.getSubtotalAmount(), order.getDiscountAmount(), order.getDiscountCode(),
                order.getStatus(), order.getPaymentMethod(), fulfillmentStatusOf(order),
                order.getUpiReference(), order.getUpiScreenshotPath(), order.getPaymentReviewNote(),
                DeliveryInfo.from(order), itemResponses);
    }

    /**
     * Older rows can have a null fulfillment status; treat them as still awaiting
     * delivery so the customer history always shows a definite state.
     */
    private FulfillmentStatus fulfillmentStatusOf(PurchaseOrder order) {
        return order.getFulfillmentStatus() == null
                ? FulfillmentStatus.AWAITING_DELIVERY
                : order.getFulfillmentStatus();
    }
}
