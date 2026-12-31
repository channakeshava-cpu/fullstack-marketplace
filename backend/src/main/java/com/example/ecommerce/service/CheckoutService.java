
package com.example.ecommerce.service;

import com.example.ecommerce.dto.CreateOrderRequest;
import com.example.ecommerce.dto.OrderResponse;
import com.example.ecommerce.entity.Cart;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.repository.CartRepository;
import com.example.ecommerce.repository.UserRepository;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.example.ecommerce.entity.CheckoutIdempotency;
import com.example.ecommerce.repository.CheckoutIdempotencyRepository;

import java.util.List;

@Service
public class CheckoutService {

    private final CartRepository cartRepository;
    private final UserRepository userRepository;
    private final OrderService orderService;
    private final CheckoutIdempotencyRepository checkoutIdempotencyRepository;

    public CheckoutService(
            CartRepository cartRepository,
            UserRepository userRepository,
            OrderService orderService,
            CheckoutIdempotencyRepository checkoutIdempotencyRepository
    ) {
        this.cartRepository = cartRepository;
        this.userRepository = userRepository;
        this.orderService = orderService;
        this.checkoutIdempotencyRepository = checkoutIdempotencyRepository;
    }


    @Transactional
    public OrderResponse checkout(String idempotencyKey) {

        if (idempotencyKey == null ||
                idempotencyKey.isBlank() ||
                idempotencyKey.length() > 100) {
            throw new IllegalArgumentException(
                    "A valid Idempotency-Key header is required");
        }

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        String email = authentication.getName();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Authenticated user not found"));

        // Lock the cart first. This serializes checkout attempts
        // for the same customer.
        Cart cart = cartRepository.findByUserIdForUpdate(user.getId())
                .orElseThrow(() ->
                        new IllegalStateException("Cart not found"));

        // Check whether this checkout attempt already succeeded.
        CheckoutIdempotency existing =
                checkoutIdempotencyRepository
                        .findByUserIdAndIdempotencyKey(
                                user.getId(),
                                idempotencyKey
                        )
                        .orElse(null);

        if (existing != null) {

            if (existing.getOrderId() == null) {
                throw new IllegalStateException(
                        "Checkout request is already being processed");
            }

            return orderService.getOrderById(existing.getOrderId());
        }

        if (cart.getItems().isEmpty()) {
            throw new IllegalStateException(
                    "Cannot checkout an empty cart");
        }

        // Register this checkout attempt.
        CheckoutIdempotency idempotency =
                checkoutIdempotencyRepository.saveAndFlush(
                        new CheckoutIdempotency(
                                user.getId(),
                                idempotencyKey
                        )
                );

        List<CreateOrderRequest.OrderItemRequest> orderItems =
                cart.getItems()
                        .stream()
                        .map(item ->
                                new CreateOrderRequest.OrderItemRequest(
                                        item.getProduct().getId(),
                                        item.getQuantity()
                                )
                        )
                        .toList();

        OrderResponse orderResponse =
                orderService.createOrderForUser(user, orderItems);

        // Associate the idempotency record with the created order.
        idempotency.setOrderId(orderResponse.orderId());

        // Clear cart only after order creation succeeds.
        cart.getItems().clear();
        cart.updateTimestamp();

        cartRepository.save(cart);

        return orderResponse;
    }

}
