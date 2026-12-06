package com.example.ecommerce.adminservices;

import com.example.ecommerce.entity.Role;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.repository.UserRepository;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class AdminBootstrapRunner implements ApplicationRunner {
    private static final Pattern BCRYPT_HASH = Pattern.compile("^\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}$");

    private final UserRepository userRepository;
    private final String username;
    private final String email;
    private final String passwordHash;

    public AdminBootstrapRunner(
            UserRepository userRepository,
            @Value("${app.admin-bootstrap.username:}") String username,
            @Value("${app.admin-bootstrap.email:}") String email,
            @Value("${app.admin-bootstrap.password-hash:}") String passwordHash) {
        this.userRepository = userRepository;
        this.username = username;
        this.email = email;
        this.passwordHash = passwordHash;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.existsByRole(Role.ADMIN)) {
            return;
        }
        if (username.isBlank() || email.isBlank() || passwordHash.isBlank()) {
            throw new IllegalStateException("No ADMIN account exists. Configure ADMIN_USERNAME, ADMIN_EMAIL, and ADMIN_PASSWORD_HASH.");
        }
        if (!BCRYPT_HASH.matcher(passwordHash).matches()) {
            throw new IllegalStateException("ADMIN_PASSWORD_HASH must contain a valid BCrypt hash.");
        }
        if (userRepository.existsByUsername(username) || userRepository.existsByEmail(email)) {
            throw new IllegalStateException("The configured admin username or email is already in use.");
        }

        userRepository.save(new User(username, email, passwordHash, Role.ADMIN));
    }
}
