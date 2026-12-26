package com.example.ecommerce.dto;

import java.time.OffsetDateTime;
import java.util.Set;

public record RegisterResponse(
        Long id,
        String name,
        String email,
        Set<String> roles,
        OffsetDateTime createdAt
) {
}
