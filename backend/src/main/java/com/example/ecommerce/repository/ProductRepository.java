package com.example.ecommerce.repository;

import com.example.ecommerce.dto.ProductSummaryDTO;
import com.example.ecommerce.entity.Product;
import com.example.ecommerce.projection.ProductSummary;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.List;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product,Long>,
        JpaSpecificationExecutor<Product> {

    @EntityGraph(attributePaths ={"category"})
    List<Product> findByNameContainingIgnoreCase(String keyword);


    @EntityGraph(attributePaths = {"category"})
    Page<Product> findByNameContainingIgnoreCase(
            String keyword,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"category"})
    Page<Product> findByPriceBetween(
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"category"})
    Page<Product> findByNameContainingIgnoreCaseAndPriceBetween(
            String keyword,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"category"})
    Page<Product> findByActive(
            Boolean active,
            Pageable pageable
    );

    @Query(
            value = "Select p FROM Product p JOIN FETCH p.category",
            countQuery = "SELECT COUNT(p) FROM Product p"
    )
    Page<Product> findAllWithCategory(Pageable pageable);

    @EntityGraph(attributePaths={"category"})
    @Query("SELECT p FROM Product p")
    Page<Product> findAllWithCategoryUsingEntityGraph(Pageable pageable);

    @Query("""
         SELECT
             p.id AS id,
             p.name AS name,
             p.price AS price,
             c.name AS categoryName
         FROM Product p
         JOIN p.category c""")
    Page<ProductSummary> findAllProductSummaries(Pageable pageable);

    @Query("""
    SELECT new com.example.ecommerce.dto.ProductSummaryDTO(
        p.id,
        p.name,
        p.price,
        c.name
        )
        FROM Product p
        JOIN p.category c
    """)
    Page<ProductSummaryDTO> findAllProductSummaryDTOs(Pageable pageable);

    <T> Page<T> findByActiveTrue(Pageable pageable,Class<T> type);

    @Override
    @EntityGraph(attributePaths = {"category"})
    Page<Product> findAll(
            Specification<Product> spec,
            Pageable pageable
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Product p WHERE p.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") Long id);

}
