package com.example.ecommerce.projection;

import java.math.BigDecimal;

public interface ProductDetails {

    Long getId();

    String getName();

    String getDescription();

    BigDecimal getPrice();

    Integer getStockQuantity();

    CategoryInfo getCategory();

    interface CategoryInfo{
        String getName();
    }
}
