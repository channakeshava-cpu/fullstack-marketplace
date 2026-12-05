package com.example.ecommerce.dto;

import com.example.ecommerce.entity.Product;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public class ProductResponse {

    private Long id;
    private String name;
    private String description;
    private BigDecimal price;
    private Integer stockQuantity;
    private Boolean active;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    private Long categoryId;
    private String categoryName;

    private Long version;

    public ProductResponse(Product product){
        this.id = product.getId();
        this.name = product.getName();
        this.description = product.getDescription();
        this.price = product.getPrice();
        this.stockQuantity = product.getStockQuantity();
        this.active = product.getActive();
        this.createdAt = product.getCreatedAt();
        this.updatedAt = product.getUpdatedAt();

        this.categoryId = product.getCategory().getId();
        this.categoryName = product.getCategory().getName();

        this.version = product.getVersion();

    }

    public Long getId(){
        return id;
    }

    public String getName(){
        return name;
    }

    public String getDescription(){
        return description;
    }

    public BigDecimal getPrice(){
        return price;

    }

    public Integer getStockQuantity(){
        return stockQuantity;
    }

    public Boolean getActive(){
        return active;
    }

    public OffsetDateTime getCreatedAt(){
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt(){
        return updatedAt;
    }

    public Long getCategoryId(){
        return categoryId;
    }

    public String getCategoryName(){
        return categoryName;
    }

    public Long getVersion(){
        return version;
    }
}
