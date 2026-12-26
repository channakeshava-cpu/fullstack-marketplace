package com.example.ecommerce.dto;

import com.example.ecommerce.entity.SellerStatus;

import java.time.OffsetDateTime;

public record SellerResponse(
        Long id,
        Long userId,
        String storeName,
        SellerStatus status,
        OffsetDateTime createdAt
) {
}
