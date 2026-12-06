package com.example.ecommerce.auth;

import com.example.ecommerce.entity.Role;
import java.time.Instant;

public record LoginResult(String username, Role role, String token, Instant expiresAt) {
}
