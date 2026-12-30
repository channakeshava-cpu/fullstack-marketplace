
package com.example.ecommerce.service;

import com.example.ecommerce.dto.cart.CartResponse;
import com.example.ecommerce.dto.cart.AddCartItemRequest;
import com.example.ecommerce.dto.cart.UpdateCartItemRequest;

import com.example.ecommerce.entity.Cart;
import com.example.ecommerce.entity.CartItem;
import com.example.ecommerce.entity.Product;
import com.example.ecommerce.entity.User;

import com.example.ecommerce.exception.CartItemNotFoundException;
import com.example.ecommerce.exception.InsufficientStockException;
import com.example.ecommerce.exception.ProductNotFoundException;

import com.example.ecommerce.repository.CartItemRepository;
import com.example.ecommerce.repository.CartRepository;
import com.example.ecommerce.repository.ProductRepository;
import com.example.ecommerce.repository.UserRepository;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@Transactional
public class CartService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;

    public CartService(
            CartRepository cartRepository,
            CartItemRepository cartItemRepository,
            ProductRepository productRepository,
            UserRepository userRepository
    ) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
    }

    private Cart getOrCreateCart() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        String email = authentication.getName();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Authenticated user not found"
                        )
                );

        return cartRepository.findByUserId(user.getId())
                .orElseGet(() ->
                        cartRepository.save(new Cart(user))
                );
    }


    public CartResponse getCart() {

        Cart cart = getOrCreateCart();

        BigDecimal totalAmount = BigDecimal.ZERO;

        java.util.List<CartResponse.CartItemResponse> items =
                new java.util.ArrayList<>();

        for (CartItem item : cart.getItems()) {

            Product product = item.getProduct();

            BigDecimal subtotal = product.getPrice()
                    .multiply(BigDecimal.valueOf(item.getQuantity()));

            totalAmount = totalAmount.add(subtotal);

            items.add(new CartResponse.CartItemResponse(
                    item.getId(),
                    product.getId(),
                    product.getName(),
                    product.getPrice(),
                    item.getQuantity(),
                    subtotal,
                    product.getStockQuantity(),
                    product.getActive()
            ));
        }

        return new CartResponse(
                cart.getId(),
                items,
                totalAmount
        );
    }


    public CartResponse addItem(AddCartItemRequest request) {

        Cart cart = getOrCreateCartForUpdate();

        Product product = productRepository.findById(request.productId())
                .orElseThrow(() ->
                        new ProductNotFoundException(
                                "Product not found with id: " + request.productId()
                        )
                );

        if (!Boolean.TRUE.equals(product.getActive())) {
            throw new IllegalStateException(
                    "Product is currently inactive: " + product.getName()
            );
        }

        CartItem existingItem = cartItemRepository
                .findByCartIdAndProductId(cart.getId(), product.getId())
                .orElse(null);

        int requestedQuantity = request.quantity();

        int finalQuantity = requestedQuantity;

        if (existingItem != null) {
            finalQuantity += existingItem.getQuantity();
        }

        if (finalQuantity > product.getStockQuantity()) {
            throw new InsufficientStockException(
                    "Insufficient stock for " + product.getName()
                            + ". Available stock: " + product.getStockQuantity()
            );
        }

        if (existingItem != null) {

            existingItem.setQuantity(finalQuantity);

        } else {

            CartItem newItem = new CartItem(product, requestedQuantity);

            cart.addItem(newItem);
        }

        cartRepository.save(cart);

        return getCart();
    }


    public CartResponse updateItem(
            Long cartItemId,
            UpdateCartItemRequest request
    ) {

        Cart cart = getOrCreateCartForUpdate();

        CartItem item = cart.getItems()
                .stream()
                .filter(cartItem ->
                        cartItem.getId().equals(cartItemId)
                )
                .findFirst()
                .orElseThrow(() ->
                        new CartItemNotFoundException(
                                "Cart item not found: " + cartItemId
                        )
                );

        Product product = item.getProduct();

        if (!Boolean.TRUE.equals(product.getActive())) {
            throw new IllegalStateException(
                    "Product is currently inactive: " + product.getName()
            );
        }

        if (request.quantity() > product.getStockQuantity()) {
            throw new InsufficientStockException(
                    "Insufficient stock for " + product.getName()
                            + ". Available stock: " + product.getStockQuantity()
            );
        }

        item.setQuantity(request.quantity());

        cartRepository.save(cart);

        return getCart();
    }

    public CartResponse removeItem(Long cartItemId) {

        Cart cart = getOrCreateCartForUpdate();

        CartItem item = cart.getItems()
                .stream()
                .filter(cartItem ->
                        cartItem.getId().equals(cartItemId)
                )
                .findFirst()
                .orElseThrow(() ->
                        new CartItemNotFoundException(
                                "Cart item not found: " + cartItemId
                        )
                );

        cart.removeItem(item);

        cartRepository.save(cart);

        return getCart();
    }

    public CartResponse clearCart() {

        Cart cart = getOrCreateCartForUpdate();

        cart.getItems().clear();
        cart.updateTimestamp();

        cartRepository.save(cart);

        return getCart();
    }

    private Cart getOrCreateCartForUpdate() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        String email = authentication.getName();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Authenticated user not found"
                        )
                );

        return cartRepository.findByUserIdForUpdate(user.getId())
                .orElseGet(() ->
                        cartRepository.save(new Cart(user))
                );
    }

}
