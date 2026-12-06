package com.example.ecommerce.repository;

import com.example.ecommerce.entity.UserToken;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TokenRepository extends JpaRepository<UserToken, Long> {
    @EntityGraph(attributePaths = "user")
    Optional<UserToken> findByTokenAndExpiresAtAfter(String token, Instant now);

    void deleteByToken(String token);

    void deleteByUser_Id(Long userId);
}
