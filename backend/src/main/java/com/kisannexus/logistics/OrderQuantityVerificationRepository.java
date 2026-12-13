package com.kisannexus.logistics;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrderQuantityVerificationRepository extends JpaRepository<OrderQuantityVerification, Long> {
    List<OrderQuantityVerification> findByOrderItemOrderIdOrderByVerifiedAtDesc(Long orderId);
    Optional<OrderQuantityVerification> findByIdAndOrderItemOrderId(Long id, Long orderId);
}
