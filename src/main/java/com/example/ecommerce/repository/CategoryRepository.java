package com.example.ecommerce.repository;

import com.example.ecommerce.entity.Category;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, Long> {
    Optional<Category> findByName(String name);
    Optional<Category> findFirstByNameIgnoreCase(String name);
    Optional<Category> findFirstByNameIgnoreCaseAndDeletedAtIsNull(String name);
    boolean existsByName(String name);
    boolean existsByNameIgnoreCase(String name);
    Optional<Category> findByIdAndDeletedAtIsNull(Long id);
    List<Category> findAllByOrderByNameAsc();
    List<Category> findAllByDeletedAtIsNullOrderByNameAsc();
}
