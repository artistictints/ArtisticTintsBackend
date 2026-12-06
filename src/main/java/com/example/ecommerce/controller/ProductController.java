package com.example.ecommerce.controller;

import com.example.ecommerce.dto.ProductListResponse;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.filter.AuthenticationFilter;
import com.example.ecommerce.service.ProductService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
public class ProductController {
    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public ProductListResponse getProducts(
            @RequestAttribute(name = AuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE, required = false) User user,
            @RequestParam(required = false) String category) {
        return productService.getProducts(user == null ? null : user.getUsername(), category);
    }
}
