package com.example.ecommerce.admincontrollers;

import com.example.ecommerce.auth.LoginResult;
import com.example.ecommerce.adminservices.AdminAccessDeniedException;
import com.example.ecommerce.dto.ApiErrorResponse;
import com.example.ecommerce.dto.LoginRequest;
import com.example.ecommerce.dto.LoginResponse;
import com.example.ecommerce.adminservices.AdminAuthService;
import jakarta.validation.Valid;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.ExceptionHandler;

@RestController
@RequestMapping("/admin/auth")
public class AdminAuthController {
    private final AdminAuthService adminAuthService;
    private final boolean secureCookie;
    private final String cookieSameSite;

    public AdminAuthController(AdminAuthService adminAuthService,
                               @Value("${app.auth.cookie-secure:false}") boolean secureCookie,
                               @Value("${app.auth.cookie-same-site:Lax}") String cookieSameSite) {
        this.adminAuthService = adminAuthService;
        this.secureCookie = secureCookie;
        this.cookieSameSite = normalizeSameSite(cookieSameSite);
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        LoginResult result = adminAuthService.login(request.username(), request.password());
        ResponseCookie cookie = ResponseCookie.from("authToken", result.token())
                .httpOnly(true)
                .secure(isSecure())
                .path("/")
                .sameSite(cookieSameSite)
                .maxAge(Duration.between(Instant.now(), result.expiresAt()))
                .build();

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(new LoginResponse(result.username(), result.role()));
    }

    @ExceptionHandler(AdminAccessDeniedException.class)
    public ResponseEntity<ApiErrorResponse> handleAccessDenied(AdminAccessDeniedException exception) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(new ApiErrorResponse("Access denied"));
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
