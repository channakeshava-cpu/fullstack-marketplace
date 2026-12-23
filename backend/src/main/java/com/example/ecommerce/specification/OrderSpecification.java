package com.example.ecommerce.specification;

import com.example.ecommerce.entity.Order;
import org.springframework.data.jpa.domain.Specification;

public class OrderSpecification {

    public static Specification<Order> hasStatus(String status){
        return (root,query,criteriaBuilder) ->
                criteriaBuilder.equal(root.get("status"),status);
    }
}
