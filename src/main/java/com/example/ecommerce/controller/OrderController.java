package com.example.ecommerce.controller;

import com.example.ecommerce.dto.OrderHistoryResponse;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.filter.AuthenticationFilter;
import com.example.ecommerce.service.OrderService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public OrderHistoryResponse getOrders(
            @RequestAttribute(AuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE) User user) {
        return orderService.getOrders(user);
    }
}
