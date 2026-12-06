package com.example.ecommerce.repository;

import com.example.ecommerce.entity.Product;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {
    @Query("select p from Product p where p.category.id = :categoryId "
            + "and p.deletedAt is null and p.category.deletedAt is null")
    List<Product> findByCategoryId(@Param("categoryId") Long categoryId);
    boolean existsByCategoryId(Long categoryId);

    @Query("select distinct p from Product p join fetch p.category left join fetch p.images "
            + "where p.deletedAt is null and p.category.deletedAt is null "
            + "and (:categoryName is null or lower(p.category.name) = lower(:categoryName))")
    List<Product> findCatalogProducts(@Param("categoryName") String categoryName);

    @Query("select distinct p from Product p join fetch p.category left join fetch p.images "
            + "where p.id = :id and p.deletedAt is null")
    Optional<Product> findDetailedById(@Param("id") Long id);

    @Query("select distinct p from Product p join fetch p.category left join fetch p.images "
            + "where p.id = :id and p.deletedAt is null and p.category.deletedAt is null")
    Optional<Product> findBuyableById(@Param("id") Long id);
}
