package com.example.ecommerce.service;

import com.example.ecommerce.auth.JwtService;
import com.example.ecommerce.auth.LoginResult;
import com.example.ecommerce.adminservices.AdminAccessDeniedException;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.entity.UserToken;
import com.example.ecommerce.entity.Role;
import com.example.ecommerce.repository.TokenRepository;
import com.example.ecommerce.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final UserRepository userRepository;
    private final TokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository, TokenRepository tokenRepository,
                       PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public LoginResult login(String username, String rawPassword) {
        User user = userRepository.findByUsername(username)
                .filter(candidate -> passwordEncoder.matches(rawPassword, candidate.getPassword()))
                .filter(candidate -> candidate.getRole() == Role.CUSTOMER)
                .orElseThrow(InvalidCredentialsException::new);

        return issueToken(user);
    }

    @Transactional
    public LoginResult loginAdmin(String username, String rawPassword) {
        User user = userRepository.findByUsername(username)
                .filter(candidate -> passwordEncoder.matches(rawPassword, candidate.getPassword()))
                .orElseThrow(InvalidCredentialsException::new);

        if (user.getRole() != Role.ADMIN) {
            throw new AdminAccessDeniedException();
        }

        return issueToken(user);
    }

    @Transactional
    public void logout(String token) {
        tokenRepository.deleteByToken(token);
    }

    private LoginResult issueToken(User user) {
        LoginResult result = jwtService.createToken(user);
        tokenRepository.save(new UserToken(user, result.token(), result.expiresAt()));
        return result;
    }
}
