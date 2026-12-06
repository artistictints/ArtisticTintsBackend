package com.example.ecommerce.dto;

import com.example.ecommerce.entity.Role;
import com.example.ecommerce.entity.User;
import java.time.LocalDateTime;

public record AdminUserResponse(
        Long id,
        String username,
        String email,
        Role role,
        LocalDateTime createdAt) {

    public static AdminUserResponse from(User user) {
        return new AdminUserResponse(user.getId(), user.getUsername(), user.getEmail(),
                user.getRole(), user.getCreatedAt());
    }
}
