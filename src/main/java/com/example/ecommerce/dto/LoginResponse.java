package com.example.ecommerce.dto;

import com.example.ecommerce.entity.Role;

public record LoginResponse(String username, Role role) {
}
