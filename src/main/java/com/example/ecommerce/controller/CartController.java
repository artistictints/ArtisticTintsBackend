package com.example.ecommerce.controller;

import com.example.ecommerce.dto.ApiErrorResponse;
import com.example.ecommerce.dto.CartAddRequest;
import com.example.ecommerce.dto.CartCountResponse;
import com.example.ecommerce.dto.CartResponse;
import com.example.ecommerce.dto.CartItemResponse;
import com.example.ecommerce.dto.CartRemoveRequest;
import com.example.ecommerce.dto.CartUpdateRequest;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.filter.AuthenticationFilter;
import com.example.ecommerce.service.CartException;
import com.example.ecommerce.service.CartService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cart")
public class CartController {
    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @PostMapping("/add")
    public ResponseEntity<CartItemResponse> addProduct(
            @Valid @RequestBody CartAddRequest request,
            @RequestAttribute(AuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE) User user) {
        return ResponseEntity.ok(cartService.addProduct(user, request.productId()));
    }

    @GetMapping("/count")
    public CartCountResponse getCartCount(
            @RequestAttribute(AuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE) User user) {
        return new CartCountResponse(cartService.getCartCount(user));
    }

    @GetMapping
    public CartResponse getCart(
            @RequestAttribute(AuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE) User user) {
        return cartService.getCart(user);
    }

    @PutMapping("/update")
    public ResponseEntity<CartItemResponse> updateProduct(
            @Valid @RequestBody CartUpdateRequest request,
            @RequestAttribute(AuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE) User user) {
        return cartService.updateProductQuantity(user, request.productId(), request.quantity())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @DeleteMapping("/remove")
    public ResponseEntity<Void> removeProduct(
            @Valid @RequestBody CartRemoveRequest request,
            @RequestAttribute(AuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE) User user) {
        cartService.removeProduct(user, request.productId());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/clear")
    public ResponseEntity<Void> clearCart(
            @RequestAttribute(AuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE) User user) {
        cartService.clearCart(user);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(CartException.class)
    public ResponseEntity<ApiErrorResponse> handleCartError(CartException exception) {
        return ResponseEntity.badRequest().body(new ApiErrorResponse(exception.getMessage()));
    }
}
