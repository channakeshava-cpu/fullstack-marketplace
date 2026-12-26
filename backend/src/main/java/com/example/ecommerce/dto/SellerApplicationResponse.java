package com.example.ecommerce.dto;

import com.example.ecommerce.entity.SellerStatus;

import java.time.OffsetDateTime;

public record SellerApplicationResponse(
        Long sellerId,
        Long userId,
        String userName,
        String email,
        String storeName,
        SellerStatus status,
        OffsetDateTime createdAt
) {
}
