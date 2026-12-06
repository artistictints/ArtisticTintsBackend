package com.example.ecommerce.service;

import com.example.ecommerce.adminservices.AdminCategoryService;
import com.example.ecommerce.entity.Category;
import com.example.ecommerce.entity.Product;
import com.example.ecommerce.entity.ProductImage;
import com.example.ecommerce.repository.CategoryRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class ProductSampleData implements CommandLineRunner {

    private final CategoryRepository categoryRepository;
    private final AdminCategoryService adminCategoryService;

    public ProductSampleData(CategoryRepository categoryRepository, AdminCategoryService adminCategoryService) {
        this.categoryRepository = categoryRepository;
        this.adminCategoryService = adminCategoryService;
    }

    @Override
    @Transactional
    public void run(String... args) {
        removeRetiredCategories();
        List<Category> categories = new ArrayList<>();

        seedCategory(categories, "Original Art", List.of(
                new ProductSeed("Coastal Evening", "A calm original study in sea and sky.", "89.00", 5, "https://images.unsplash.com/photo-1579783902614-a3fb3927b6a5?auto=format&fit=crop&w=1200&q=85"),
                new ProductSeed("Garden in Blue", "An expressive floral painting for a quiet corner.", "125.00", 3, "https://images.unsplash.com/photo-1577083552431-6e5fd01aa342?auto=format&fit=crop&w=1200&q=85"),
                new ProductSeed("Soft Forms", "A small abstract original with gentle movement.", "74.50", 4, "https://images.unsplash.com/photo-1541961017774-22349e4a1262?auto=format&fit=crop&w=1200&q=85")));
        categoryRepository.saveAll(categories);
    }

    private void removeRetiredCategories() {
        for (String name : List.of("Art Prints", "Creative Stationery", "Handmade Decor", "Wearable Art")) {
            categoryRepository.findFirstByNameIgnoreCaseAndDeletedAtIsNull(name)
                    .ifPresent(category -> adminCategoryService.delete(category.getId()));
        }
    }

    private void seedCategory(List<Category> categories, String name, List<ProductSeed> seeds) {
        Category category = categoryRepository.findByName(name).orElseGet(() -> new Category(name));
        if (category.getProducts().isEmpty()) {
            for (ProductSeed seed : seeds) {
                addProduct(category, seed.name(), seed.description(), seed.price(), seed.stock(), seed.imageUrl());
            }
        }
        categories.add(category);
    }

    private void addProduct(Category category, String name, String description, String price,
                            int stock, String imageUrl) {
        Product product = new Product(name, description, new BigDecimal(price), stock);
        product.addImage(new ProductImage(imageUrl));
        category.addProduct(product);
    }

    private record ProductSeed(String name, String description, String price, int stock, String imageUrl) {
    }
}
