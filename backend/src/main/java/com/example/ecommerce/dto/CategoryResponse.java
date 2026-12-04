package com.example.ecommerce.dto;

import com.example.ecommerce.entity.Category;

import java.time.OffsetDateTime;

public class CategoryResponse {

    private Long id;
    private String name;
    private String description;
    private OffsetDateTime createdAt;

    public CategoryResponse(Category category){
        this.id = category.getId();
        this.name = category.getName();
        this.description = category.getDescription();
        this.createdAt = category.getCreatedAt();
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

    public OffsetDateTime getCreatedAt(){
        return createdAt;
    }
}
