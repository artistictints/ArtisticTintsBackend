package com.example.ecommerce.adminservices;

import com.example.ecommerce.auth.LoginResult;
import com.example.ecommerce.service.AuthService;
import org.springframework.stereotype.Service;

@Service
public class AdminAuthService {
    private final AuthService authService;

    public AdminAuthService(AuthService authService) {
        this.authService = authService;
    }

    public LoginResult login(String username, String password) {
        return authService.loginAdmin(username, password);
    }
}
