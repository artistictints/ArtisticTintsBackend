package com.example.ecommerce.service;

import com.example.ecommerce.dto.ProductListResponse;
import com.example.ecommerce.dto.ProductResponse;
import com.example.ecommerce.entity.OrderStatus;
import com.example.ecommerce.repository.OrderItemRepository;
import com.example.ecommerce.repository.ProductRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {
    private final ProductRepository productRepository;
    private final OrderItemRepository orderItemRepository;

    public ProductService(ProductRepository productRepository, OrderItemRepository orderItemRepository) {
        this.productRepository = productRepository;
        this.orderItemRepository = orderItemRepository;
    }

    @Transactional(readOnly = true)
    public ProductListResponse getProducts(String username, String categoryName) {
        String filter = categoryName == null || categoryName.isBlank() ? null : categoryName.trim();
        Map<Long, Long> popularity = new LinkedHashMap<>();
        for (var entry : orderItemRepository.findProductPopularity(OrderStatus.SUCCESS)) {
            Long unitsSold = entry.getUnitsSold();
            popularity.put(entry.getProductId(), unitsSold == null ? 0L : unitsSold);
        }

        List<ProductResponse> products = productRepository.findCatalogProducts(filter).stream()
                .map(product -> new ProductResponse(
                        product.getId(),
                        product.getName(),
                        product.getDescription(),
                        product.getPrice(),
                        product.getCategory().getName(),
                        product.getImages().stream().map(image -> image.getImageUrl()).toList(),
                        popularity.getOrDefault(product.getId(), 0L)))
                .toList();
        return new ProductListResponse(username, products);
    }
}
