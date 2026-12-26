package com.example.ecommerce.repository;

import com.example.ecommerce.entity.Seller;
import com.example.ecommerce.entity.SellerStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SellerRepository extends JpaRepository<Seller,Long> {

    Optional<Seller> findByUserId(Long userId);

    Optional<Seller> findByUserEmail(String email);

    Optional<Seller> findById(Long id);

    List<Seller> findByStatusOrderByCreatedAtAsc(SellerStatus status);

    List<Seller> findAllByOrderByCreatedAtDesc();

    boolean existsByStoreName(String storeName);
}
