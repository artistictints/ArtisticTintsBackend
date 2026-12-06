package com.example.ecommerce.service;

import com.example.ecommerce.dto.UserRegistrationRequest;
import com.example.ecommerce.entity.Role;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public User register(UserRegistrationRequest request) {
        ensureRegistrationAvailable(request.username(), request.email());
        User user = new User(request.username(), request.email(),
                passwordEncoder.encode(request.password()), Role.CUSTOMER);
        return userRepository.save(user);
    }

    /**
     * Fails fast when a username or email is already taken. Used both when a
     * registration starts and when the verified account is finally created.
     */
    public void ensureRegistrationAvailable(String username, String email) {
        if (userRepository.existsByUsername(username)) {
            throw new DuplicateUserException("Username is already in use");
        }
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateUserException("Email is already in use");
        }
    }

    /**
     * Persists a customer whose password was already encoded when the
     * registration started. Duplicate checks run again to close the gap
     * between starting and verifying.
     */
    @Transactional
    public User registerVerified(String username, String email, String encodedPassword) {
        ensureRegistrationAvailable(username, email);
        User user = new User(username, email, encodedPassword, Role.CUSTOMER);
        return userRepository.save(user);
    }
}
