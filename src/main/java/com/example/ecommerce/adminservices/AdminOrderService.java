package com.example.ecommerce.adminservices;

import com.example.ecommerce.dto.AdminOrderOverviewResponse;
import com.example.ecommerce.dto.AdminOrderOverviewResponse.Customer;
import com.example.ecommerce.dto.AdminOrderOverviewResponse.OrderEntry;
import com.example.ecommerce.dto.OrderHistoryResponse;
import com.example.ecommerce.entity.FulfillmentStatus;
import com.example.ecommerce.entity.OrderItem;
import com.example.ecommerce.entity.OrderStatus;
import com.example.ecommerce.entity.PaymentMethod;
import com.example.ecommerce.entity.PurchaseOrder;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.repository.OrderItemRepository;
import com.example.ecommerce.repository.PurchaseOrderRepository;
import com.example.ecommerce.service.PaymentService;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdminOrderService {
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final OrderItemRepository orderItemRepository;
    private final PaymentService paymentService;

    public AdminOrderService(PurchaseOrderRepository purchaseOrderRepository,
                             OrderItemRepository orderItemRepository,
                             PaymentService paymentService) {
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.orderItemRepository = orderItemRepository;
        this.paymentService = paymentService;
    }

    @Transactional(readOnly = true)
    public AdminOrderOverviewResponse getOverview() {
        List<PurchaseOrder> received = purchaseOrderRepository
                .findAllByStatusAndFulfillmentStatusOrderByCreatedAtDesc(
                        OrderStatus.SUCCESS, FulfillmentStatus.AWAITING_DELIVERY);
        List<PurchaseOrder> delivered = purchaseOrderRepository
                .findAllByStatusAndFulfillmentStatusInOrderByCreatedAtDesc(
                        OrderStatus.SUCCESS,
                        List.of(FulfillmentStatus.DELIVERED, FulfillmentStatus.CLOSED));
        List<PurchaseOrder> unsuccessful = Stream.concat(
                        purchaseOrderRepository.findAllByStatusOrderByCreatedAtDesc(OrderStatus.PENDING).stream(),
                        purchaseOrderRepository.findAllByStatusOrderByCreatedAtDesc(OrderStatus.FAILED).stream())
                .sorted(Comparator.comparing(PurchaseOrder::getCreatedAt, Comparator.reverseOrder()))
                .toList();

        List<PurchaseOrder> all = Stream.of(received, delivered, unsuccessful)
                .flatMap(List::stream)
                .toList();
        if (all.isEmpty()) {
            return new AdminOrderOverviewResponse(List.of(), List.of(), List.of());
        }

        List<Long> orderIds = all.stream().map(PurchaseOrder::getId).toList();
        Map<Long, List<OrderItem>> itemsByOrder = orderItemRepository.findAllByOrder_IdIn(orderIds).stream()
                .collect(Collectors.groupingBy(item -> item.getOrder().getId()));

        return new AdminOrderOverviewResponse(
                toEntries(received, itemsByOrder),
                toEntries(delivered, itemsByOrder),
                toEntries(unsuccessful, itemsByOrder));
    }

    @Transactional
    public void markDelivered(Long orderId) {
        PurchaseOrder order = findSuccessfulOrder(orderId);
        if (fulfillmentStatusOf(order) != FulfillmentStatus.AWAITING_DELIVERY) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Only received orders can be marked delivered");
        }
        order.setFulfillmentStatus(FulfillmentStatus.DELIVERED);
    }

    @Transactional
    public void closeOrder(Long orderId) {
        PurchaseOrder order = findSuccessfulOrder(orderId);
        if (fulfillmentStatusOf(order) != FulfillmentStatus.DELIVERED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Only delivered orders can be closed");
        }
        order.setFulfillmentStatus(FulfillmentStatus.CLOSED);
    }

    @Transactional
    public void approveUpiOrder(Long orderId) {
        paymentService.approveUpiOrder(orderId);
    }

    @Transactional
    public void rejectUpiOrder(Long orderId, String note) {
        paymentService.rejectUpiOrder(orderId, note);
    }

    private PurchaseOrder findSuccessfulOrder(Long orderId) {
        return purchaseOrderRepository.findByIdAndStatus(orderId, OrderStatus.SUCCESS)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
    }

    private FulfillmentStatus fulfillmentStatusOf(PurchaseOrder order) {
        return order.getFulfillmentStatus() == null
                ? FulfillmentStatus.AWAITING_DELIVERY
                : order.getFulfillmentStatus();
    }

    private List<OrderEntry> toEntries(List<PurchaseOrder> orders, Map<Long, List<OrderItem>> itemsByOrder) {
        return orders.stream()
                .map(order -> toEntry(order, itemsByOrder.getOrDefault(order.getId(), Collections.emptyList())))
                .toList();
    }

    private OrderEntry toEntry(PurchaseOrder order, List<OrderItem> items) {
        User customer = order.getUser();
        return new OrderEntry(
                order.getId(),
                order.getCreatedAt(),
                order.getStatus(),
                fulfillmentStatusOf(order),
                order.getTotal(),
                order.getSubtotalAmount(),
                order.getDiscountAmount(),
                order.getDiscountCode(),
                order.getCurrency(),
                order.getRazorpayOrderId(),
                order.getRazorpayPaymentId(),
                order.getPaymentMethod(),
                order.getUpiReference(),
                order.getUpiScreenshotPath(),
                order.getPaymentReviewNote(),
                new Customer(customer.getId(), customer.getUsername(), customer.getEmail()),
                OrderHistoryResponse.DeliveryInfo.from(order),
                items.stream().map(this::toItem).toList());
    }

    private OrderHistoryResponse.OrderHistoryItem toItem(OrderItem item) {
        BigDecimal lineTotal = item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
        String imageUrl = item.getProduct().getImages().stream()
                .map(image -> image.getImageUrl())
                .findFirst()
                .orElse(null);
        return new OrderHistoryResponse.OrderHistoryItem(
                item.getProduct().getName(),
                item.getProduct().getDescription(),
                imageUrl,
                item.getQuantity(),
                item.getUnitPrice(),
                lineTotal);
    }
}
