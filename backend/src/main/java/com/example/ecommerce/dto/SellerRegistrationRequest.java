package com.example.ecommerce.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SellerRegistrationRequest(

        @NotBlank(message = "Store name is required")
        @Size(min = 3,max = 150,
            message = "Store name must contain between 3 and 150 characters")
        String storeName
) {
}
