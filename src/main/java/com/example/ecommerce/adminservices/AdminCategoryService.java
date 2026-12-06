package com.example.ecommerce.adminservices;

import com.example.ecommerce.dto.CategoryResponse;
import com.example.ecommerce.dto.CategoryWriteRequest;
import com.example.ecommerce.entity.Category;
import com.example.ecommerce.entity.Product;
import com.example.ecommerce.repository.CartItemRepository;
import com.example.ecommerce.repository.CategoryRepository;
import com.example.ecommerce.repository.ProductRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdminCategoryService {
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final CartItemRepository cartItemRepository;

    public AdminCategoryService(CategoryRepository categoryRepository, ProductRepository productRepository,
                                CartItemRepository cartItemRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.cartItemRepository = cartItemRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> getCategories() {
        return categoryRepository.findAllByDeletedAtIsNullOrderByNameAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public CategoryResponse create(CategoryWriteRequest request) {
        String name = normalize(request.name());
        ensureNameAvailable(name, null);
        return toResponse(categoryRepository.save(new Category(name)));
    }

    @Transactional
    public CategoryResponse update(Long id, CategoryWriteRequest request) {
        Category category = findCategory(id);
        String name = normalize(request.name());
        ensureNameAvailable(name, id);
        category.setName(name);
        category.setReportName(name);
        return toResponse(categoryRepository.save(category));
    }

    @Transactional
    public void delete(Long id) {
        Category category = findCategory(id);

        List<Product> products = productRepository.findByCategoryId(id);
        for (Product product : products) {
            cartItemRepository.deleteByProduct_Id(product.getId());
            product.softDelete();
        }
        if (!products.isEmpty()) {
            productRepository.saveAll(products);
        }

        category.softDelete(archivedName(category));
        categoryRepository.save(category);
    }

    private String archivedName(Category category) {
        String suffix = " (deleted " + category.getId() + ")";
        String base = category.getName();
        int maxBaseLength = 100 - suffix.length();
        if (base.length() > maxBaseLength) {
            base = base.substring(0, maxBaseLength);
        }
        return base + suffix;
    }

    private void ensureNameAvailable(String name, Long currentId) {
        categoryRepository.findFirstByNameIgnoreCaseAndDeletedAtIsNull(name)
                .filter(existing -> !existing.getId().equals(currentId))
                .ifPresent(existing -> {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "A category with this name already exists");
                });
    }

    private String normalize(String name) {
        return name.trim();
    }

    private Category findCategory(Long id) {
        return categoryRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found"));
    }

    private CategoryResponse toResponse(Category category) {
        return new CategoryResponse(category.getId(), category.getName());
    }
}
