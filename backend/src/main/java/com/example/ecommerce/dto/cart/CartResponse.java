package com.example.ecommerce.dto.cart;

import java.math.BigDecimal;
import java.util.List;

public record CartResponse(

        Long cartId,
        List<CartItemResponse> items,
        BigDecimal totalAmount

) {

    public record CartItemResponse(

            Long cartItemId,
            Long productId,
            String productName,
            BigDecimal unitPrice,
            Integer quantity,
            BigDecimal subtotal,
            Integer availableStock,
            Boolean active

    ) {
    }
}