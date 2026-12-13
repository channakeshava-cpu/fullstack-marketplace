package com.example.ecommerce.projection;

import java.math.BigDecimal;

public interface ProductSummary {

    Long getId();

    String getName();

    BigDecimal getPrice();

    String getCategoryName();
}
