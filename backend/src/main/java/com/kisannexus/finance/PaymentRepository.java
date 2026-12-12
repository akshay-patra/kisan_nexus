package com.kisannexus.finance;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    List<Payment> findByFarmerIdOrderByCreatedAtDesc(Long farmerId);
    List<Payment> findByBuyerIdOrderByCreatedAtDesc(Long buyerId);
    List<Payment> findByOrderIdOrderByCreatedAtDesc(Long orderId);
    Optional<Payment> findByPaymentReference(String paymentReference);
    Optional<Payment> findByIdempotencyKey(String idempotencyKey);
    Optional<Payment> findByGatewayOrderRef(String gatewayOrderRef);
    Optional<Payment> findByGatewayPaymentRef(String gatewayPaymentRef);
}
