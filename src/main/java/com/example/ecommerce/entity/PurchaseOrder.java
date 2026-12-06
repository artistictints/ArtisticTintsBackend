package com.example.ecommerce.entity;

import com.example.ecommerce.entity.Address;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.hibernate.annotations.ColumnDefault;

@Entity
@Table(name = "purchase_orders", uniqueConstraints = {
        @UniqueConstraint(name = "uk_purchase_orders_razorpay_id", columnNames = "razorpay_order_id")
})
public class PurchaseOrder {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "razorpay_order_id", nullable = false, length = 64)
    private String razorpayOrderId;

    @Column(name = "razorpay_payment_id", unique = true, length = 64)
    private String razorpayPaymentId;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private OrderStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "fulfillment_status", nullable = false, length = 24)
    @ColumnDefault("'AWAITING_DELIVERY'")
    private FulfillmentStatus fulfillmentStatus;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "direct_product_id")
    private Product directProduct;

    @Column(name = "direct_quantity")
    private Integer directQuantity;

    @Column(name = "direct_unit_price", precision = 12, scale = 2)
    private BigDecimal directUnitPrice;

    @Column(name = "shipping_amount", precision = 12, scale = 2)
    @ColumnDefault("0.00")
    private BigDecimal shippingAmount = BigDecimal.ZERO;

    @Column(name = "subtotal_amount", precision = 12, scale = 2)
    private BigDecimal subtotalAmount;

    @Column(name = "discount_amount", precision = 12, scale = 2)
    @ColumnDefault("0.00")
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Column(name = "discount_code", length = 40)
    private String discountCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 16)
    @ColumnDefault("'RAZORPAY'")
    private PaymentMethod paymentMethod = PaymentMethod.RAZORPAY;

    @Column(name = "upi_reference", length = 80)
    private String upiReference;

    @Column(name = "upi_screenshot_path", length = 255)
    private String upiScreenshotPath;

    @Column(name = "upi_screenshot_name", length = 180)
    private String upiScreenshotName;

    @Column(name = "payment_review_note", length = 500)
    private String paymentReviewNote;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "delivery_address_id")
    private Long deliveryAddressId;

    @Column(name = "delivery_label", length = 12)
    private String deliveryLabel;

    @Column(name = "delivery_recipient", length = 100)
    private String deliveryRecipient;

    @Column(name = "delivery_phone", length = 30)
    private String deliveryPhone;

    @Column(name = "delivery_line1", length = 180)
    private String deliveryLine1;

    @Column(name = "delivery_line2", length = 180)
    private String deliveryLine2;

    @Column(name = "delivery_city", length = 100)
    private String deliveryCity;

    @Column(name = "delivery_state", length = 100)
    private String deliveryState;

    @Column(name = "delivery_pincode", length = 10)
    private String deliveryPincode;

    @Column(name = "delivery_country", length = 50)
    private String deliveryCountry;

    @Column(name = "delivery_min_date")
    private LocalDate deliveryMinDate;

    @Column(name = "delivery_max_date")
    private LocalDate deliveryMaxDate;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected PurchaseOrder() {
        // Required by JPA.
    }

    public PurchaseOrder(User user, String razorpayOrderId, BigDecimal total, String currency) {
        this(user, razorpayOrderId, total, currency, null, null, null);
    }

    public PurchaseOrder(User user, String razorpayOrderId, BigDecimal total, String currency,
                         Product directProduct, Integer directQuantity, BigDecimal directUnitPrice) {
        this.user = user;
        this.razorpayOrderId = razorpayOrderId;
        this.total = total;
        this.currency = currency;
        this.directProduct = directProduct;
        this.directQuantity = directQuantity;
        this.directUnitPrice = directUnitPrice;
        this.status = OrderStatus.PENDING;
        this.fulfillmentStatus = FulfillmentStatus.AWAITING_DELIVERY;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public String getRazorpayOrderId() { return razorpayOrderId; }
    public String getRazorpayPaymentId() { return razorpayPaymentId; }
    public BigDecimal getTotal() { return total; }
    public String getCurrency() { return currency; }
    public OrderStatus getStatus() { return status; }
    public FulfillmentStatus getFulfillmentStatus() { return fulfillmentStatus; }
    public Product getDirectProduct() { return directProduct; }
    public Integer getDirectQuantity() { return directQuantity; }
    public BigDecimal getDirectUnitPrice() { return directUnitPrice; }
    public BigDecimal getShippingAmount() { return shippingAmount; }
    public BigDecimal getSubtotalAmount() {
        if (subtotalAmount != null) {
            return subtotalAmount;
        }
        BigDecimal shipping = shippingAmount == null ? BigDecimal.ZERO : shippingAmount;
        return total == null ? BigDecimal.ZERO : total.subtract(shipping).max(BigDecimal.ZERO);
    }
    public BigDecimal getDiscountAmount() {
        return discountAmount == null ? BigDecimal.ZERO : discountAmount;
    }
    public String getDiscountCode() { return discountCode; }
    public Long getDeliveryAddressId() { return deliveryAddressId; }
    public String getDeliveryLabel() { return deliveryLabel; }
    public String getDeliveryRecipient() { return deliveryRecipient; }
    public String getDeliveryPhone() { return deliveryPhone; }
    public String getDeliveryLine1() { return deliveryLine1; }
    public String getDeliveryLine2() { return deliveryLine2; }
    public String getDeliveryCity() { return deliveryCity; }
    public String getDeliveryState() { return deliveryState; }
    public String getDeliveryPincode() { return deliveryPincode; }
    public String getDeliveryCountry() { return deliveryCountry; }
    public LocalDate getDeliveryMinDate() { return deliveryMinDate; }
    public LocalDate getDeliveryMaxDate() { return deliveryMaxDate; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public String getUpiReference() { return upiReference; }
    public String getUpiScreenshotPath() { return upiScreenshotPath; }
    public String getUpiScreenshotName() { return upiScreenshotName; }
    public String getPaymentReviewNote() { return paymentReviewNote; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public boolean isDirectCheckout() {
        return directProduct != null && directQuantity != null && directUnitPrice != null;
    }
    public void applyDiscount(BigDecimal subtotalAmount, BigDecimal discountAmount, String discountCode) {
        this.subtotalAmount = subtotalAmount == null ? null : subtotalAmount;
        this.discountAmount = discountAmount == null ? BigDecimal.ZERO : discountAmount;
        this.discountCode = discountCode == null || discountCode.isBlank() ? null : discountCode;
    }

    public void applyDelivery(Address address,
                              BigDecimal shippingAmount,
                              LocalDate deliveryMinDate,
                              LocalDate deliveryMaxDate) {
        this.shippingAmount = shippingAmount == null ? BigDecimal.ZERO : shippingAmount;
        this.deliveryAddressId = address.getId();
        this.deliveryLabel = address.getLabel() == null ? null : address.getLabel().name();
        this.deliveryRecipient = address.getRecipientName();
        this.deliveryPhone = address.getPhone();
        this.deliveryLine1 = address.getAddressLine1();
        this.deliveryLine2 = address.getAddressLine2();
        this.deliveryCity = address.getCity();
        this.deliveryState = address.getState();
        this.deliveryPincode = address.getPincode();
        this.deliveryCountry = address.getCountry();
        this.deliveryMinDate = deliveryMinDate;
        this.deliveryMaxDate = deliveryMaxDate;
    }

    public void confirmCod() {
        this.paymentMethod = PaymentMethod.COD;
        this.status = OrderStatus.SUCCESS;
        this.fulfillmentStatus = FulfillmentStatus.AWAITING_DELIVERY;
    }

    public void applyUpiSubmission(String upiReference) {
        this.paymentMethod = PaymentMethod.UPI;
        this.upiReference = upiReference;
        this.status = OrderStatus.PENDING;
    }

    public void attachUpiScreenshot(String path, String originalName) {
        this.upiScreenshotPath = path;
        this.upiScreenshotName = originalName;
    }

    public void approveUpiPayment() {
        this.status = OrderStatus.SUCCESS;
        this.paymentReviewNote = null;
        this.reviewedAt = LocalDateTime.now();
    }

    public void rejectUpiPayment(String note) {
        this.status = OrderStatus.FAILED;
        this.paymentReviewNote = note == null || note.isBlank() ? null : note.trim();
        this.reviewedAt = LocalDateTime.now();
    }

    public void setRazorpayPaymentId(String razorpayPaymentId) { this.razorpayPaymentId = razorpayPaymentId; }
    public void setStatus(OrderStatus status) { this.status = status; }
    public void setFulfillmentStatus(FulfillmentStatus fulfillmentStatus) { this.fulfillmentStatus = fulfillmentStatus; }
}
