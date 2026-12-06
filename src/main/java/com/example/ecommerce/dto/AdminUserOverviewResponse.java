package com.example.ecommerce.dto;

import com.example.ecommerce.entity.OrderStatus;
import com.example.ecommerce.entity.Role;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record AdminUserOverviewResponse(
        Long id,
        String username,
        String email,
        Role role,
        LocalDateTime createdAt,
        List<OrderEntry> orders) {

    public record OrderEntry(
            Long id,
            LocalDateTime date,
            OrderStatus status,
            BigDecimal totalAmount,
            List<OrderHistoryResponse.OrderHistoryItem> items) {
    }
}
