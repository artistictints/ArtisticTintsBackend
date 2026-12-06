package com.example.ecommerce.dto;

import com.example.ecommerce.entity.Role;

public record UserProfileResponse(String username, Role role) {
}
