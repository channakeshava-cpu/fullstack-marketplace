package com.example.ecommerce.dto;

import java.math.BigDecimal;

public record ProductSummaryDTO(
        Long id,
        String name,
        BigDecimal price,
        String categoryName
) {}
