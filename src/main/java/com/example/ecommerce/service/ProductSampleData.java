package com.example.ecommerce.service;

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

    public ProductSampleData(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        List<Category> categories = new ArrayList<>();

        seedCategory(categories, "Original Art", List.of(
                new ProductSeed("Coastal Evening", "A calm original study in sea and sky.", "89.00", 5, "https://images.unsplash.com/photo-1579783902614-a3fb3927b6a5?auto=format&fit=crop&w=1200&q=85"),
                new ProductSeed("Garden in Blue", "An expressive floral painting for a quiet corner.", "125.00", 3, "https://images.unsplash.com/photo-1577083552431-6e5fd01aa342?auto=format&fit=crop&w=1200&q=85"),
                new ProductSeed("Soft Forms", "A small abstract original with gentle movement.", "74.50", 4, "https://images.unsplash.com/photo-1541961017774-22349e4a1262?auto=format&fit=crop&w=1200&q=85")));
        seedCategory(categories, "Art Prints", List.of(
                new ProductSeed("Blue Line Study", "A fine art print with a clean, modern palette.", "24.00", 30, "https://images.unsplash.com/photo-1578301978693-85fa9c0320b9?auto=format&fit=crop&w=1200&q=85"),
                new ProductSeed("Wildflower Notes", "A bright botanical print made for gallery walls.", "19.50", 24, "https://images.unsplash.com/photo-1579783900882-c0d3dad7b119?auto=format&fit=crop&w=1200&q=85"),
                new ProductSeed("Sunlit Shapes", "A playful abstract print in warm, soft tones.", "22.00", 18, "https://images.unsplash.com/photo-1577083288073-40892c0860a4?auto=format&fit=crop&w=1200&q=85")));
        seedCategory(categories, "Handmade Decor", List.of(
                new ProductSeed("Painted Trinket Tray", "A hand-finished tray for everyday keepsakes.", "32.00", 12, "https://images.unsplash.com/photo-1490312278390-ab64016e0aa9?auto=format&fit=crop&w=1200&q=85"),
                new ProductSeed("Studio Ceramic Vase", "A sculptural handmade vase with a soft matte finish.", "48.00", 8, "https://images.unsplash.com/photo-1578749556568-bc2c40e68b61?auto=format&fit=crop&w=1200&q=85"),
                new ProductSeed("Little Colorful Planter", "A cheerful ceramic planter for small plants.", "28.00", 10, "https://images.unsplash.com/photo-1485955900006-10f4d324d411?auto=format&fit=crop&w=1200&q=85")));
        seedCategory(categories, "Creative Stationery", List.of(
                new ProductSeed("Color Study Notebook", "A pocket notebook for sketches and bright ideas.", "12.00", 25, "https://images.unsplash.com/photo-1531346878377-a5be20888e57?auto=format&fit=crop&w=1200&q=85"),
                new ProductSeed("Botanical Note Cards", "A set of illustrated cards for thoughtful messages.", "16.50", 20, "https://images.unsplash.com/photo-1517842645767-c639042777db?auto=format&fit=crop&w=1200&q=85"),
                new ProductSeed("Studio Sketchbook", "A sturdy sketchbook ready for everyday creativity.", "21.00", 15, "https://images.unsplash.com/photo-1455390582262-044cdead277a?auto=format&fit=crop&w=1200&q=85")));
        seedCategory(categories, "Wearable Art", List.of(
                new ProductSeed("Painted Silk Scarf", "A light scarf with an expressive, artful print.", "42.00", 9, "https://images.unsplash.com/photo-1601924994987-69e26d50dc26?auto=format&fit=crop&w=1200&q=85"),
                new ProductSeed("Color Block Tote", "A roomy everyday tote with a creative finish.", "29.00", 14, "https://images.unsplash.com/photo-1590874103328-eac38a683ce7?auto=format&fit=crop&w=1200&q=85"),
                new ProductSeed("Maker's Enamel Pin", "A small wearable accent inspired by the studio.", "9.50", 32, "https://images.unsplash.com/photo-1576566588028-4147f3842f27?auto=format&fit=crop&w=1200&q=85")));

        categoryRepository.saveAll(categories);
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
