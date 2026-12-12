package com.kisannexus.finance;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface RefundRepository extends JpaRepository<Refund, Long> {
    List<Refund> findByFarmerIdOrderByCreatedAtDesc(Long farmerId);
    List<Refund> findByBuyerIdOrderByCreatedAtDesc(Long buyerId);
    List<Refund> findByPaymentIdOrderByCreatedAtDesc(Long paymentId);
    Optional<Refund> findByIdempotencyKey(String idempotencyKey);
}
