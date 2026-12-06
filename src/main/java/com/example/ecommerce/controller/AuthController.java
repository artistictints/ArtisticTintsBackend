package com.example.ecommerce.controller;

import com.example.ecommerce.auth.LoginResult;
import com.example.ecommerce.dto.LoginRequest;
import com.example.ecommerce.dto.LoginResponse;
import com.example.ecommerce.service.AuthService;
import jakarta.validation.Valid;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;
    private final boolean secureCookie;
    private final String cookieSameSite;

    public AuthController(AuthService authService,
                          @Value("${app.auth.cookie-secure:false}") boolean secureCookie,
                          @Value("${app.auth.cookie-same-site:Lax}") String cookieSameSite) {
        this.authService = authService;
        this.secureCookie = secureCookie;
        this.cookieSameSite = normalizeSameSite(cookieSameSite);
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        LoginResult result = authService.login(request.username(), request.password());
        ResponseCookie cookie = ResponseCookie.from("authToken", result.token())
                .httpOnly(true)
                .secure(isSecure())
                .path("/")
                .sameSite(cookieSameSite)
                .maxAge(Duration.between(java.time.Instant.now(), result.expiresAt()))
                .build();

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(new LoginResponse(result.username(), result.role()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@CookieValue("authToken") String token) {
        authService.logout(token);
        ResponseCookie clearedCookie = ResponseCookie.from("authToken", "")
                .httpOnly(true)
                .secure(isSecure())
                .path("/")
                .sameSite(cookieSameSite)
                .maxAge(Duration.ZERO)
                .build();
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, clearedCookie.toString())
                .build();
    }

    private boolean isSecure() {
        return secureCookie || "None".equalsIgnoreCase(cookieSameSite);
    }

    private static String normalizeSameSite(String value) {
        if (value == null) {
            return "Lax";
        }
        if (value.equalsIgnoreCase("Strict")) {
            return "Strict";
        }
        if (value.equalsIgnoreCase("None")) {
            return "None";
        }
        return "Lax";
    }
}
