package com.example.ecommerce.specification;

import com.example.ecommerce.entity.Product;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.Locale;

public class ProductSpecifications {
    public static Specification<Product> hasKeyword(String keyword){
        return (root,query,criteriaBuilder)->{
            if(keyword == null || keyword.isBlank()){
                return criteriaBuilder.conjunction();
            }

            return criteriaBuilder.like(
                    criteriaBuilder.lower(root.get("name")),
                    "%"+keyword.toLowerCase(Locale.ROOT)+"%"
            );
        };
    }

    public static Specification<Product> hasPriceBetween(
            BigDecimal minPrice,
            BigDecimal maxPrice){
        return (root,query,criteriaBuilder)->{
            if(minPrice == null || maxPrice == null){
                return criteriaBuilder.conjunction();
            }

            return criteriaBuilder.between(
                    root.get("price"),
                    minPrice,
                    maxPrice
            );
        };
    }

    public static Specification<Product> hasActiveStatus(Boolean active){
        return (root,query,criteriaBuilder) -> {
            if(active==null){
                return criteriaBuilder.conjunction();
            }
            return criteriaBuilder.equal(
                    root.get("active"),
                    active
            );
        };
    }

}
