
package com.example.ecommerce.repository;

import com.example.ecommerce.entity.CheckoutIdempotency;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CheckoutIdempotencyRepository
        extends JpaRepository<CheckoutIdempotency, Long> {

    Optional<CheckoutIdempotency> findByUserIdAndIdempotencyKey(
            Long userId,
            String idempotencyKey
    );
}
