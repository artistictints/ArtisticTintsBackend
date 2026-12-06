package com.example.ecommerce.service;

import com.example.ecommerce.dto.CartItemResponse;
import com.example.ecommerce.dto.CartLineResponse;
import com.example.ecommerce.dto.CartResponse;
import com.example.ecommerce.entity.CartItem;
import com.example.ecommerce.entity.Product;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.repository.CartItemRepository;
import com.example.ecommerce.repository.ProductRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CartService {
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;

    public CartService(CartItemRepository cartItemRepository, ProductRepository productRepository) {
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
    }

    @Transactional
    public CartItemResponse addProduct(User user, Long productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new CartException("Product does not exist"));
        if (product.isDeleted()) {
            throw new CartException("This product is no longer available");
        }

        Optional<CartItem> existingItem = cartItemRepository.findByUser_IdAndProduct_Id(user.getId(), productId);
        if (existingItem.isPresent()) {
            CartItem item = existingItem.get();
            int nextQuantity = item.getQuantity() + 1;
            if (nextQuantity > product.getStock()) {
                throw new CartException("Adding this product would exceed the available stock of "
                        + product.getStock());
            }
            item.setQuantity(nextQuantity);
            return toResponse(cartItemRepository.save(item));
        }

        if (product.getStock() < 1) {
            throw new CartException("This product is out of stock");
        }
        CartItem item = new CartItem(user, product, 1);
        return toResponse(cartItemRepository.save(item));
    }

    @Transactional
    public void clearCart(User user) {
        cartItemRepository.deleteByUser_Id(user.getId());
    }

    @Transactional(readOnly = true)
    public long getCartCount(User user) {
        return cartItemRepository.sumQuantityByUserId(user.getId());
    }

    @Transactional
    public Optional<CartItemResponse> updateProductQuantity(User user, Long productId, int quantity) {
        CartItem item = cartItemRepository.findByUser_IdAndProduct_Id(user.getId(), productId)
                .orElseThrow(() -> new CartException("This product is not in your cart"));
        int availableStock = item.getProduct().getStock();
        if (quantity > availableStock) {
            throw new CartException("Requested quantity exceeds available stock of " + availableStock);
        }
        if (quantity == 0) {
            cartItemRepository.delete(item);
            return Optional.empty();
        }
        item.setQuantity(quantity);
        return Optional.of(toResponse(cartItemRepository.save(item)));
    }

    @Transactional
    public void removeProduct(User user, Long productId) {
        CartItem item = cartItemRepository.findByUser_IdAndProduct_Id(user.getId(), productId)
                .orElseThrow(() -> new CartException("This product is not in your cart"));
        cartItemRepository.delete(item);
    }

    @Transactional(readOnly = true)
    public CartResponse getCart(User user) {
        List<CartLineResponse> items = cartItemRepository.findAllByUser_IdOrderByIdAsc(user.getId()).stream()
                .map(item -> {
                    Product product = item.getProduct();
                    BigDecimal lineTotal = product.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
                    return new CartLineResponse(item.getId(), product.getId(), product.getName(),
                            product.getPrice(), item.getQuantity(), lineTotal,
                            product.getImages().stream().map(image -> image.getImageUrl()).toList());
                })
                .toList();
        BigDecimal total = items.stream().map(CartLineResponse::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CartResponse(items, total);
    }

    private CartItemResponse toResponse(CartItem item) {
        return new CartItemResponse(item.getId(), item.getProduct().getId(),
                item.getProduct().getName(), item.getQuantity());
    }
}
