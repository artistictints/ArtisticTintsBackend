package com.example.ecommerce.adminservices;

import com.example.ecommerce.dto.AdminUserOverviewResponse;
import com.example.ecommerce.dto.AdminUserResponse;
import com.example.ecommerce.dto.AdminUserUpdateRequest;
import com.example.ecommerce.dto.OrderHistoryResponse;
import com.example.ecommerce.entity.OrderItem;
import com.example.ecommerce.entity.PurchaseOrder;
import com.example.ecommerce.entity.Role;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.repository.AddressRepository;
import com.example.ecommerce.repository.CartItemRepository;
import com.example.ecommerce.repository.OrderItemRepository;
import com.example.ecommerce.repository.PurchaseOrderRepository;
import com.example.ecommerce.repository.TokenRepository;
import com.example.ecommerce.repository.UserRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdminUserService {
    private final UserRepository userRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final OrderItemRepository orderItemRepository;
    private final CartItemRepository cartItemRepository;
    private final AddressRepository addressRepository;
    private final TokenRepository tokenRepository;

    public AdminUserService(UserRepository userRepository,
                            PurchaseOrderRepository purchaseOrderRepository,
                            OrderItemRepository orderItemRepository,
                            CartItemRepository cartItemRepository,
                            AddressRepository addressRepository,
                            TokenRepository tokenRepository) {
        this.userRepository = userRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.orderItemRepository = orderItemRepository;
        this.cartItemRepository = cartItemRepository;
        this.addressRepository = addressRepository;
        this.tokenRepository = tokenRepository;
    }

    @Transactional(readOnly = true)
    public List<AdminUserOverviewResponse> getOverview() {
        List<User> users = userRepository.findAll(Sort.by("id"));
        List<PurchaseOrder> orders = purchaseOrderRepository.findAllByOrderByCreatedAtDesc();
        Map<Long, List<PurchaseOrder>> ordersByUser = orders.stream()
                .collect(Collectors.groupingBy(order -> order.getUser().getId()));

        if (orders.isEmpty()) {
            return users.stream()
                    .map(user -> toOverview(user, List.of()))
                    .toList();
        }

        List<Long> orderIds = orders.stream().map(PurchaseOrder::getId).toList();
        Map<Long, List<OrderItem>> itemsByOrder = orderItemRepository.findAllByOrder_IdIn(orderIds).stream()
                .collect(Collectors.groupingBy(item -> item.getOrder().getId()));

        return users.stream()
                .map(user -> toOverview(user, ordersByUser.getOrDefault(user.getId(), List.of()).stream()
                        .map(order -> toOrder(order, itemsByOrder.getOrDefault(order.getId(), List.of())))
                        .toList()))
                .toList();
    }

    @Transactional(readOnly = true)
    public AdminUserResponse getById(Long id) {
        return AdminUserResponse.from(findUser(id));
    }

    @Transactional
    public AdminUserResponse update(Long id, AdminUserUpdateRequest request) {
        User user = findUser(id);
        String username = request.username().trim();
        String email = request.email().trim();

        checkAvailable(userRepository.findByUsernameIgnoreCase(username), user.getId(),
                "Username is already in use");
        checkAvailable(userRepository.findByEmailIgnoreCase(email), user.getId(),
                "Email is already in use");

        user.setUsername(username);
        user.setEmail(email);
        user.setRole(Role.valueOf(request.role()));
        return AdminUserResponse.from(userRepository.save(user));
    }

    /**
     * Permanently deletes a customer account and everything that belongs to it.
     *
     * <p>Administrator accounts are protected so the store cannot lock itself
     * out. Order items are removed first because they reference both the order
     * and the product snapshots; the order rows, sessions, cart, and saved
     * addresses are then removed before the user row itself.</p>
     */
    @Transactional
    public void delete(Long id) {
        User user = findUser(id);
        if (user.getRole() == Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Administrator accounts cannot be deleted");
        }

        orderItemRepository.deleteByOrder_User_Id(id);
        purchaseOrderRepository.deleteByUser_Id(id);
        tokenRepository.deleteByUser_Id(id);
        cartItemRepository.deleteByUser_Id(id);
        addressRepository.deleteByUser_Id(id);
        userRepository.delete(user);
    }

    private AdminUserOverviewResponse toOverview(User user, List<AdminUserOverviewResponse.OrderEntry> orders) {
        return new AdminUserOverviewResponse(user.getId(), user.getUsername(), user.getEmail(),
                user.getRole(), user.getCreatedAt(), orders);
    }

    private AdminUserOverviewResponse.OrderEntry toOrder(PurchaseOrder order, List<OrderItem> items) {
        List<OrderHistoryResponse.OrderHistoryItem> entries = items.stream()
                .map(this::toItem)
                .toList();
        return new AdminUserOverviewResponse.OrderEntry(order.getId(), order.getCreatedAt(),
                order.getStatus(), order.getTotal(), entries);
    }

    private OrderHistoryResponse.OrderHistoryItem toItem(OrderItem item) {
        BigDecimal lineTotal = item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
        String imageUrl = item.getProduct().getImages().stream()
                .map(image -> image.getImageUrl())
                .findFirst()
                .orElse(null);
        return new OrderHistoryResponse.OrderHistoryItem(item.getProduct().getName(),
                item.getProduct().getDescription(), imageUrl, item.getQuantity(),
                item.getUnitPrice(), lineTotal);
    }

    private User findUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private void checkAvailable(Optional<User> existing, Long currentUserId, String message) {
        if (existing.isPresent() && !existing.get().getId().equals(currentUserId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
    }
}
