package com.example.ecommerce.entity;


import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name="orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY,optional = false)
    @JoinColumn(name = "user_id",nullable = false)
    private User user;

    @Column(name = "total_amount",nullable = false,
    precision=12 ,scale = 2)
    private BigDecimal totalAmount;

    @Column(nullable = false,length = 30)
    private String status;

    @Column(name="created_at",nullable = false,
    insertable = false,updatable = false)
    private OffsetDateTime createdAt;

    @OneToMany(
            mappedBy ="order",
            cascade = CascadeType.ALL,
            orphanRemoval = true

    )
    private List<OrderItem> items = new ArrayList<>();

    protected Order(){

    }

    public Order(User user,BigDecimal totalAmount,String status){
        this.user = user;
        this.totalAmount = totalAmount ;
        this.status = status;
    }

    public void addItem (OrderItem item){
        items.add(item);
        item.setOrder(this);
    }

    public Long getId(){
        return id;
    }

    public User getUser(){
        return user;
    }

    public void setTotalAmount(BigDecimal totalAmount){
        this.totalAmount = totalAmount;
    }

    public BigDecimal getTotalAmount(){
        return totalAmount;
    }

    public String getStatus(){
        return status;
    }

    public OffsetDateTime getCreatedAt(){
        return createdAt;
    }

    public List<OrderItem> getItems(){
        return items;
    }

    public void setStatus(String status){
        this.status = status;
    }

    public void cancel(){
        if(!"PLACED".equals(this.status)){
            throw new IllegalStateException(
                    "Only placed orders can be cancelled");
        }

        this.status = "CANCELLED";
    }

    public void ship(){
        if(!"PLACED".equals(this.status)){
            throw new IllegalStateException(
                    "Only placed orders can be shipped"
            );
        }

        this.status = "SHIPPED";
    }

    public void deliver(){
        if(!"SHIPPED".equals(this.status)){
            throw new IllegalStateException(
                    "Only shipped orders can be delivered"
            );
        }
        this.status = "DELIVERED";
    }

}
