package com.example.ecommerce.service;

import com.example.ecommerce.dto.CartResponse;
import com.example.ecommerce.dto.CodCheckoutRequest;
import com.example.ecommerce.dto.CodOrderResponse;
import com.example.ecommerce.dto.PaymentOrderResponse;
import com.example.ecommerce.dto.PaymentVerificationRequest;
import com.example.ecommerce.dto.PaymentVerificationResponse;
import com.example.ecommerce.dto.UpiCheckoutRequest;
import com.example.ecommerce.dto.UpiOrderResponse;
import com.example.ecommerce.entity.Address;
import com.example.ecommerce.entity.CartItem;
import com.example.ecommerce.entity.OrderItem;
import com.example.ecommerce.entity.OrderStatus;
import com.example.ecommerce.entity.PaymentMethod;
import com.example.ecommerce.entity.Product;
import com.example.ecommerce.entity.PurchaseOrder;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.repository.CartItemRepository;
import com.example.ecommerce.repository.OrderItemRepository;
import com.example.ecommerce.repository.ProductRepository;
import com.example.ecommerce.repository.PurchaseOrderRepository;
import com.razorpay.RazorpayException;
import com.razorpay.Utils;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.multipart.MultipartFile;

@Service
public class PaymentService {
    private static final String CURRENCY = "INR";
    private static final long MAX_PROOF_SIZE = 5L * 1024 * 1024;

    private final CartService cartService;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final OrderItemRepository orderItemRepository;
    private final AddressService addressService;
    private final ShippingService shippingService;
    private final DiscountService discountService;
    private final RestClient restClient;
    private final String keyId;
    private final String keySecret;
    private final boolean demoMode;
    private final boolean testAutoCheckout;
    private final Path paymentProofDirectory;

    public PaymentService(
            CartService cartService,
            CartItemRepository cartItemRepository,
            ProductRepository productRepository,
            PurchaseOrderRepository purchaseOrderRepository,
            OrderItemRepository orderItemRepository,
            AddressService addressService,
            ShippingService shippingService,
            DiscountService discountService,
            RestClient.Builder restClientBuilder,
            @Value("${app.razorpay.key-id:}") String keyId,
            @Value("${app.razorpay.key-secret:}") String keySecret,
            @Value("${app.payment.demo-mode:false}") boolean demoMode,
            @Value("${app.payment.test-auto-checkout:false}") boolean testAutoCheckout,
            @Value("${app.payment-upload-dir:uploads/payment-proofs}") String paymentUploadDirectory) {
        this.cartService = cartService;
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.orderItemRepository = orderItemRepository;
        this.addressService = addressService;
        this.shippingService = shippingService;
        this.discountService = discountService;
        this.restClient = restClientBuilder.baseUrl("https://api.razorpay.com/v1").build();
        this.keyId = keyId;
        this.keySecret = keySecret;
        this.demoMode = demoMode;
        this.testAutoCheckout = testAutoCheckout;
        this.paymentProofDirectory = Path.of(paymentUploadDirectory).toAbsolutePath().normalize();
    }

    @Transactional
    public PaymentOrderResponse createOrder(User user, Long addressId, String discountCode) {
        CartResponse cart = cartService.getCart(user);
        if (cart.items().isEmpty() || cart.total().compareTo(BigDecimal.ZERO) <= 0) {
            throw new PaymentException(HttpStatus.BAD_REQUEST, "Your cart is empty or has no payable total.");
        }

        BigDecimal subtotal = cart.total();
        DiscountService.AppliedDiscount discount = discountService.resolve(discountCode, subtotal);
        DeliveryDetails delivery = prepareDelivery(user, addressId);
        BigDecimal payable = payableTotal(subtotal, discount, delivery.shipping());
        long amountInPaise = toAmountInPaise(payable);

        if (demoMode) {
            String orderId = "demo_" + UUID.randomUUID().toString().replace("-", "");
            purchaseOrderRepository.save(cartOrder(user, orderId, subtotal, discount, payable, CURRENCY, delivery));
            return new PaymentOrderResponse("demo", orderId, amountInPaise, CURRENCY,
                    user.getUsername(), user.getEmail(), false);
        }

        RazorpayOrder order = createRazorpayOrder(amountInPaise);
        PurchaseOrder pendingOrder = purchaseOrderRepository.save(
                cartOrder(user, order.id(), subtotal, discount, payable, CURRENCY, delivery));

        if (testAutoCheckout) {
            completeOrderWithDummyPayment(user, pendingOrder);
            return new PaymentOrderResponse(keyId, order.id(), order.amount(), order.currency(),
                    user.getUsername(), user.getEmail(), true);
        }

        return new PaymentOrderResponse(keyId, order.id(), order.amount(), order.currency(),
                user.getUsername(), user.getEmail(), false);
    }

    @Transactional
    public PaymentOrderResponse createProductOrder(User user, Long productId, Long addressId, String discountCode) {
        Product product = productRepository.findBuyableById(productId)
                .orElseThrow(() -> new PaymentException(HttpStatus.BAD_REQUEST, "This product is not available."));
        if (product.getStock() < 1) {
            throw new PaymentException(HttpStatus.BAD_REQUEST, "This product is out of stock.");
        }
        BigDecimal itemTotal = product.getPrice();
        if (itemTotal == null || itemTotal.compareTo(BigDecimal.ZERO) <= 0) {
            throw new PaymentException(HttpStatus.BAD_REQUEST, "This product has no payable price.");
        }

        BigDecimal subtotal = itemTotal;
        DiscountService.AppliedDiscount discount = discountService.resolve(discountCode, subtotal);
        DeliveryDetails delivery = prepareDelivery(user, addressId);
        BigDecimal payable = payableTotal(subtotal, discount, delivery.shipping());
        long amountInPaise = toAmountInPaise(payable);

        if (demoMode) {
            String orderId = "demo_" + UUID.randomUUID().toString().replace("-", "");
            purchaseOrderRepository.save(productOrder(user, orderId, subtotal, discount, payable, CURRENCY,
                    product, itemTotal, delivery));
            return new PaymentOrderResponse("demo", orderId, amountInPaise, CURRENCY,
                    user.getUsername(), user.getEmail(), false);
        }

        RazorpayOrder order = createRazorpayOrder(amountInPaise);
        PurchaseOrder pendingOrder = purchaseOrderRepository.save(productOrder(user, order.id(),
                subtotal, discount, payable, CURRENCY, product, itemTotal, delivery));

        if (testAutoCheckout) {
            completeOrderWithDummyPayment(user, pendingOrder);
            return new PaymentOrderResponse(keyId, order.id(), order.amount(), order.currency(),
                    user.getUsername(), user.getEmail(), true);
        }

        return new PaymentOrderResponse(keyId, order.id(), order.amount(), order.currency(),
                user.getUsername(), user.getEmail(), false);
    }

    @Transactional
    public CodOrderResponse createCodOrder(User user, CodCheckoutRequest request) {
        if (request.productId() != null) {
            return createDirectCodOrder(user, request.productId(), request.addressId(), request.discountCode());
        }

        CartResponse cart = cartService.getCart(user);
        if (cart.items().isEmpty() || cart.total().compareTo(BigDecimal.ZERO) <= 0) {
            throw new PaymentException(HttpStatus.BAD_REQUEST, "Your cart is empty or has no payable total.");
        }
        BigDecimal subtotal = cart.total();
        DiscountService.AppliedDiscount discount = discountService.resolve(request.discountCode(), subtotal);
        DeliveryDetails delivery = prepareDelivery(user, request.addressId());
        BigDecimal payable = payableTotal(subtotal, discount, delivery.shipping());
        String orderRef = codOrderReference();
        PurchaseOrder order = cartOrder(user, orderRef, subtotal, discount, payable, CURRENCY, delivery);
        order.confirmCod();
        return finalizeCodOrder(user, purchaseOrderRepository.save(order), payable);
    }

    @Transactional
    public UpiOrderResponse createUpiOrder(User user, UpiCheckoutRequest request) {
        String reference = normalizeUpiReference(request.upiReference());
        if (request.productId() != null) {
            return createDirectUpiOrder(user, request.productId(), request.addressId(), reference,
                    request.discountCode());
        }

        CartResponse cart = cartService.getCart(user);
        if (cart.items().isEmpty() || cart.total().compareTo(BigDecimal.ZERO) <= 0) {
            throw new PaymentException(HttpStatus.BAD_REQUEST, "Your cart is empty or has no payable total.");
        }
        BigDecimal subtotal = cart.total();
        DiscountService.AppliedDiscount discount = discountService.resolve(request.discountCode(), subtotal);
        DeliveryDetails delivery = prepareDelivery(user, request.addressId());
        BigDecimal payable = payableTotal(subtotal, discount, delivery.shipping());
        String orderRef = upiOrderReference();
        PurchaseOrder order = cartOrder(user, orderRef, subtotal, discount, payable, CURRENCY, delivery);
        order.applyUpiSubmission(reference);
        purchaseOrderRepository.save(order);

        return new UpiOrderResponse(orderRef, payable, toAmountInPaise(payable), CURRENCY, reference);
    }

    @Transactional
    public void attachUpiScreenshot(User user, String orderReference, MultipartFile file) {
        PurchaseOrder order = purchaseOrderRepository
                .findForUserByRazorpayOrderIdAndStatus(user.getId(), orderReference, OrderStatus.PENDING)
                .filter(candidate -> candidate.getPaymentMethod() == PaymentMethod.UPI)
                .orElseThrow(() -> new PaymentException(HttpStatus.BAD_REQUEST,
                        "No pending UPI order was found for this payment."));

        String extension = validateProofImage(file);
        try {
            Files.createDirectories(paymentProofDirectory);
            String filename = UUID.randomUUID().toString().replace("-", "") + "." + extension;
            file.transferTo(paymentProofDirectory.resolve(filename));
            order.attachUpiScreenshot("/uploads/payment-proofs/" + filename, safeOriginalName(file.getOriginalFilename()));
            purchaseOrderRepository.save(order);
        } catch (IOException exception) {
            throw new PaymentException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "We could not save the payment screenshot. Please try again.");
        }
    }

    @Transactional
    public void approveUpiOrder(Long orderId) {
        PurchaseOrder order = findPendingUpiOrder(orderId);
        if (order.getUpiScreenshotPath() == null || order.getUpiScreenshotPath().isBlank()) {
            throw new PaymentException(HttpStatus.BAD_REQUEST,
                    "A payment screenshot is required before verifying this UPI payment.");
        }
        CheckoutItems checkoutItems = resolveCheckoutItems(order.getUser(), order);
        order.approveUpiPayment();
        purchaseOrderRepository.save(order);
        orderItemRepository.saveAll(checkoutItems.orderItems());
        if (!checkoutItems.cartItems().isEmpty()) {
            cartItemRepository.deleteAll(checkoutItems.cartItems());
        }
    }

    @Transactional
    public void rejectUpiOrder(Long orderId, String note) {
        PurchaseOrder order = findPendingUpiOrder(orderId);
        String trimmedNote = note == null ? "" : note.trim();
        if (trimmedNote.length() > 500) {
            throw new PaymentException(HttpStatus.BAD_REQUEST, "Review note must be 500 characters or fewer.");
        }
        order.rejectUpiPayment(trimmedNote);
        purchaseOrderRepository.save(order);
    }

    @Transactional
    public PaymentVerificationResponse verifyPayment(User user, PaymentVerificationRequest request) {
        PurchaseOrder pendingOrder = purchaseOrderRepository
                .findForUserByRazorpayOrderIdAndStatus(user.getId(), request.orderId(), OrderStatus.PENDING)
                .filter(order -> order.getPaymentMethod() == PaymentMethod.RAZORPAY)
                .orElseThrow(() -> new PaymentException(HttpStatus.BAD_REQUEST,
                        "No pending payment order was found for this user."));

        boolean demoOrder = demoMode && request.orderId().startsWith("demo_");
        if (!demoOrder && !isValidSignature(request)) {
            pendingOrder.setStatus(OrderStatus.FAILED);
            purchaseOrderRepository.save(pendingOrder);
            return new PaymentVerificationResponse("FAILED", "Payment signature is invalid.", request.orderId());
        }

        CheckoutItems checkoutItems = resolveCheckoutItems(user, pendingOrder);

        pendingOrder.setRazorpayPaymentId(request.paymentId());
        pendingOrder.setStatus(OrderStatus.SUCCESS);
        purchaseOrderRepository.save(pendingOrder);
        orderItemRepository.saveAll(checkoutItems.orderItems());
        if (!checkoutItems.cartItems().isEmpty()) {
            cartItemRepository.deleteAll(checkoutItems.cartItems());
        }

        return new PaymentVerificationResponse("SUCCESS", "Payment successful.", request.orderId());
    }

    private RazorpayOrder createRazorpayOrder(long amountInPaise) {
        if (keyId.isBlank() || keySecret.isBlank()) {
            throw new PaymentException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Payment is not configured. Set RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET for the backend.");
        }

        Map<String, Object> request = Map.of(
                "amount", amountInPaise,
                "currency", CURRENCY,
                "receipt", "at_" + UUID.randomUUID().toString().replace("-", ""));

        try {
            RazorpayOrder order = restClient.post()
                    .uri("/orders")
                    .headers(headers -> headers.setBasicAuth(keyId, keySecret))
                    .body(request)
                    .retrieve()
                    .body(RazorpayOrder.class);

            if (order == null || order.id() == null || order.id().isBlank()) {
                throw new PaymentException(HttpStatus.BAD_GATEWAY,
                        "The payment provider did not return a valid order.");
            }
            return order;
        } catch (RestClientException exception) {
            throw new PaymentException(HttpStatus.BAD_GATEWAY,
                    "Could not create a payment order. Check the Razorpay credentials and try again.");
        }
    }

    private DeliveryDetails prepareDelivery(User user, Long addressId) {
        Address address = addressService.findOwned(user, addressId);
        BigDecimal shipping;
        try {
            shipping = shippingService.calculateCharge(address.getPincode());
        } catch (IllegalArgumentException exception) {
            throw new PaymentException(HttpStatus.BAD_REQUEST, exception.getMessage());
        }
        ShippingService.DeliveryWindow window = shippingService.deliveryWindow();
        return new DeliveryDetails(address, shipping, window.earliest(), window.latest());
    }

    private BigDecimal payableTotal(BigDecimal subtotal, DiscountService.AppliedDiscount discount,
                                    BigDecimal shipping) {
        BigDecimal safeShipping = shipping == null ? BigDecimal.ZERO : shipping;
        return subtotal.subtract(discount.amount()).add(safeShipping).max(BigDecimal.ZERO);
    }

    private PurchaseOrder cartOrder(User user, String razorpayOrderId, BigDecimal subtotal,
                                    DiscountService.AppliedDiscount discount, BigDecimal payable,
                                    String currency, DeliveryDetails delivery) {
        PurchaseOrder order = new PurchaseOrder(user, razorpayOrderId, payable, currency);
        order.applyDiscount(subtotal, discount.amount(), discount.code());
        order.applyDelivery(delivery.address(), delivery.shipping(),
                delivery.earliest(), delivery.latest());
        return order;
    }

    private PurchaseOrder productOrder(User user, String razorpayOrderId, BigDecimal subtotal,
                                       DiscountService.AppliedDiscount discount, BigDecimal payable,
                                       String currency, Product product, BigDecimal itemTotal,
                                       DeliveryDetails delivery) {
        PurchaseOrder order = new PurchaseOrder(user, razorpayOrderId, payable, currency,
                product, 1, itemTotal);
        order.applyDiscount(subtotal, discount.amount(), discount.code());
        order.applyDelivery(delivery.address(), delivery.shipping(),
                delivery.earliest(), delivery.latest());
        return order;
    }

    private long toAmountInPaise(BigDecimal total) {
        try {
            return total.movePointRight(2).longValueExact();
        } catch (ArithmeticException exception) {
            throw new PaymentException(HttpStatus.BAD_REQUEST, "The order total must be a valid INR amount.");
        }
    }

    private void completeOrderWithDummyPayment(User user, PurchaseOrder pendingOrder) {
        CheckoutItems checkoutItems = resolveCheckoutItems(user, pendingOrder);

        pendingOrder.setRazorpayPaymentId("test_auto_" + pendingOrder.getRazorpayOrderId());
        pendingOrder.setStatus(OrderStatus.SUCCESS);
        purchaseOrderRepository.save(pendingOrder);
        orderItemRepository.saveAll(checkoutItems.orderItems());
        if (!checkoutItems.cartItems().isEmpty()) {
            cartItemRepository.deleteAll(checkoutItems.cartItems());
        }
    }

    private UpiOrderResponse createDirectUpiOrder(User user, Long productId, Long addressId,
                                                  String reference, String discountCode) {
        Product product = productRepository.findBuyableById(productId)
                .orElseThrow(() -> new PaymentException(HttpStatus.BAD_REQUEST, "This product is not available."));
        if (product.getStock() < 1) {
            throw new PaymentException(HttpStatus.BAD_REQUEST, "This product is out of stock.");
        }
        BigDecimal itemTotal = product.getPrice();
        if (itemTotal == null || itemTotal.compareTo(BigDecimal.ZERO) <= 0) {
            throw new PaymentException(HttpStatus.BAD_REQUEST, "This product has no payable price.");
        }

        BigDecimal subtotal = itemTotal;
        DiscountService.AppliedDiscount discount = discountService.resolve(discountCode, subtotal);
        DeliveryDetails delivery = prepareDelivery(user, addressId);
        BigDecimal payable = payableTotal(subtotal, discount, delivery.shipping());
        String orderRef = upiOrderReference();
        PurchaseOrder order = productOrder(user, orderRef, subtotal, discount, payable, CURRENCY,
                product, itemTotal, delivery);
        order.applyUpiSubmission(reference);
        purchaseOrderRepository.save(order);

        return new UpiOrderResponse(orderRef, payable, toAmountInPaise(payable), CURRENCY, reference);
    }

    private CodOrderResponse createDirectCodOrder(User user, Long productId, Long addressId,
                                                  String discountCode) {
        Product product = productRepository.findBuyableById(productId)
                .orElseThrow(() -> new PaymentException(HttpStatus.BAD_REQUEST, "This product is not available."));
        if (product.getStock() < 1) {
            throw new PaymentException(HttpStatus.BAD_REQUEST, "This product is out of stock.");
        }
        BigDecimal itemTotal = product.getPrice();
        if (itemTotal == null || itemTotal.compareTo(BigDecimal.ZERO) <= 0) {
            throw new PaymentException(HttpStatus.BAD_REQUEST, "This product has no payable price.");
        }

        BigDecimal subtotal = itemTotal;
        DiscountService.AppliedDiscount discount = discountService.resolve(discountCode, subtotal);
        DeliveryDetails delivery = prepareDelivery(user, addressId);
        BigDecimal payable = payableTotal(subtotal, discount, delivery.shipping());
        PurchaseOrder order = productOrder(user, codOrderReference(), subtotal, discount, payable, CURRENCY,
                product, itemTotal, delivery);
        order.confirmCod();
        return finalizeCodOrder(user, purchaseOrderRepository.save(order), payable);
    }

    private CodOrderResponse finalizeCodOrder(User user, PurchaseOrder order, BigDecimal payable) {
        CheckoutItems checkoutItems = resolveCheckoutItems(user, order);
        orderItemRepository.saveAll(checkoutItems.orderItems());
        if (!checkoutItems.cartItems().isEmpty()) {
            cartItemRepository.deleteAll(checkoutItems.cartItems());
        }
        return new CodOrderResponse(order.getRazorpayOrderId(), payable, order.getCurrency(),
                order.getStatus().name());
    }

    private String codOrderReference() {
        return "cod_" + UUID.randomUUID().toString().replace("-", "");
    }

    private String normalizeUpiReference(String reference) {
        if (reference == null || reference.isBlank()) {
            throw new PaymentException(HttpStatus.BAD_REQUEST, "Enter the UPI payment reference number.");
        }
        String trimmed = reference.trim();
        if (trimmed.length() > 80) {
            throw new PaymentException(HttpStatus.BAD_REQUEST, "UPI reference must be 80 characters or fewer.");
        }
        return trimmed;
    }

    private String upiOrderReference() {
        return "upi_" + UUID.randomUUID().toString().replace("-", "");
    }

    private PurchaseOrder findPendingUpiOrder(Long orderId) {
        return purchaseOrderRepository
                .findByIdAndStatusAndPaymentMethod(orderId, OrderStatus.PENDING, PaymentMethod.UPI)
                .orElseThrow(() -> new PaymentException(HttpStatus.NOT_FOUND,
                        "No pending UPI payment was found for this order."));
    }

    private String validateProofImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new PaymentException(HttpStatus.BAD_REQUEST, "Choose a payment screenshot to upload.");
        }
        if (file.getSize() > MAX_PROOF_SIZE) {
            throw new PaymentException(HttpStatus.BAD_REQUEST, "Payment screenshot must be 5 MB or smaller.");
        }

        byte[] header;
        try (InputStream input = file.getInputStream()) {
            header = input.readNBytes(12);
        } catch (IOException exception) {
            throw new PaymentException(HttpStatus.BAD_REQUEST, "Unable to read the payment screenshot.");
        }

        if (header.length >= 3 && (header[0] & 0xFF) == 0xFF && (header[1] & 0xFF) == 0xD8
                && (header[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        if (header.length >= 8 && (header[0] & 0xFF) == 0x89 && header[1] == 0x50
                && header[2] == 0x4E && header[3] == 0x47 && header[4] == 0x0D
                && header[5] == 0x0A && header[6] == 0x1A && header[7] == 0x0A) {
            return "png";
        }
        if (header.length >= 6 && header[0] == 'G' && header[1] == 'I' && header[2] == 'F'
                && header[3] == '8' && (header[4] == '7' || header[4] == '9') && header[5] == 'a') {
            return "gif";
        }
        if (header.length >= 12 && "RIFF".equals(new String(header, 0, 4, StandardCharsets.US_ASCII))
                && "WEBP".equals(new String(header, 8, 4, StandardCharsets.US_ASCII))) {
            return "webp";
        }
        throw new PaymentException(HttpStatus.BAD_REQUEST,
                "Use a JPEG, PNG, WebP, or GIF payment screenshot.");
    }

    private String safeOriginalName(String originalName) {
        if (originalName == null || originalName.isBlank()) {
            return "payment-screenshot";
        }
        String[] parts = originalName.replace('\\', '/').split("/");
        String fileName = parts[parts.length - 1];
        return fileName.length() > 180 ? fileName.substring(fileName.length() - 180) : fileName;
    }

    private CheckoutItems resolveCheckoutItems(User user, PurchaseOrder pendingOrder) {
        if (pendingOrder.isDirectCheckout()) {
            return new CheckoutItems(
                    List.of(new OrderItem(pendingOrder, pendingOrder.getDirectProduct(),
                            pendingOrder.getDirectQuantity(), pendingOrder.getDirectUnitPrice())),
                    List.of());
        }

        List<CartItem> cartItems = cartItemRepository.findAllForUserForUpdate(user.getId());
        List<OrderItem> orderItems = cartItems.stream()
                .map(item -> new OrderItem(pendingOrder, item.getProduct(), item.getQuantity(),
                        item.getProduct().getPrice()))
                .toList();
        return new CheckoutItems(orderItems, cartItems);
    }

    private record CheckoutItems(List<OrderItem> orderItems, List<CartItem> cartItems) {
    }

    private record DeliveryDetails(Address address, BigDecimal shipping,
                                   LocalDate earliest, LocalDate latest) {
    }

    private boolean isValidSignature(PaymentVerificationRequest request) {
        try {
            JSONObject attributes = new JSONObject();
            attributes.put("razorpay_order_id", request.orderId());
            attributes.put("razorpay_payment_id", request.paymentId());
            attributes.put("razorpay_signature", request.signature());
            return Utils.verifyPaymentSignature(attributes, keySecret);
        } catch (RazorpayException | RuntimeException exception) {
            return false;
        }
    }

    private record RazorpayOrder(String id, long amount, String currency) {
    }
}
