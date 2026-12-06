package com.example.ecommerce.repository;

import com.example.ecommerce.entity.CartItem;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Lock;
import java.util.List;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {
    @EntityGraph(attributePaths = "product")
    Optional<CartItem> findByUser_IdAndProduct_Id(Long userId, Long productId);

    @EntityGraph(attributePaths = {"product", "product.images"})
    List<CartItem> findAllByUser_IdOrderByIdAsc(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select item from CartItem item join fetch item.product "
            + "where item.user.id = :userId order by item.id asc")
    List<CartItem> findAllForUserForUpdate(@Param("userId") Long userId);

    @Query("select coalesce(sum(item.quantity), 0) from CartItem item where item.user.id = :userId")
    long sumQuantityByUserId(@Param("userId") Long userId);

    void deleteByProduct_Id(Long productId);

    void deleteByUser_Id(Long userId);
}
