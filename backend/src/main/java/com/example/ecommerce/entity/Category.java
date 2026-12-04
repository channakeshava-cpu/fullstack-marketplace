package com.example.ecommerce.entity;

import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name="categories")
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false,unique = true,length=100)
    private String name;

    private String description;

    @Column(name="created_at",nullable=false,updatable=false)
    private OffsetDateTime createdAt;

    @PrePersist
    protected void onCreate(){
        createdAt = OffsetDateTime.now();
    }
    public Category(){

    }

    @OneToMany(mappedBy = "category")
    private List<Product> products = new ArrayList<>();

    public Category(String name,String description){
        this.name = name;
        this.description = description;
    }

    public Long getId(){ return id;}

    public String getName(){return name;}

    public String getDescription(){return description;}

    public OffsetDateTime getCreatedAt(){return createdAt;}

    public void setName(String name){this.name=name;}

    public void setDescription(String description){this.description=description;}

    public List<Product> getProducts(){
        return products;
    }

    public void addProduct(Product product){
        products.add(product);
        product.setCategory(this);
    }

}
