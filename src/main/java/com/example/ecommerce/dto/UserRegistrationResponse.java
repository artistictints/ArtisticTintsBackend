package com.example.ecommerce.dto;

import com.example.ecommerce.entity.Role;
import com.example.ecommerce.entity.User;
import java.time.LocalDateTime;

public record UserRegistrationResponse(Long id, String username, String email, Role role,
                                       LocalDateTime createdAt, LocalDateTime updatedAt) {
    public static UserRegistrationResponse from(User user) {
        return new UserRegistrationResponse(user.getId(), user.getUsername(), user.getEmail(),
                user.getRole(), user.getCreatedAt(), user.getUpdatedAt());
    }
}
