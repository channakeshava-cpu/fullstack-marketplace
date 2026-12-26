package com.example.ecommerce.dto;

import java.util.Set;

public record LoginResponse(
        Long id,
        String name,
        String email,
        Set<String> roles,
        String accessToken,
        String tokenType
) {
}
