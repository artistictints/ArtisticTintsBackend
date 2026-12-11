package com.example.ecommerce.service;

import com.example.ecommerce.entity.ProductImage;
import com.example.ecommerce.repository.ProductImageRepository;
import com.example.ecommerce.util.ProductImageUrl;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Repairs product image rows that still point at a developer machine. Old admin imports stored
 * absolute loopback URLs such as {@code http://127.0.0.1:8082/uploads/product-images/x.jpg}; this
 * runner rewrites them to the portable relative path on every startup so the database self-heals
 * after a deploy, restore, or direct data import.
 */
@Component
public class ProductImageUrlBackfillRunner implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(ProductImageUrlBackfillRunner.class);

    private final ProductImageRepository productImageRepository;

    public ProductImageUrlBackfillRunner(ProductImageRepository productImageRepository) {
        this.productImageRepository = productImageRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<ProductImage> repaired = new ArrayList<>();
        for (ProductImage image : productImageRepository.findAll()) {
            String current = image.getImageUrl();
            String normalized = ProductImageUrl.normalize(current);
            if (!Objects.equals(current, normalized)) {
                image.setImageUrl(normalized);
                repaired.add(image);
            }
        }
        if (!repaired.isEmpty()) {
            productImageRepository.saveAll(repaired);
            log.warn("Normalized {} legacy localhost product image URL(s)", repaired.size());
        }
    }
}
