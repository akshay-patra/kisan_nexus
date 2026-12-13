package com.kisannexus.finance;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    List<Payment> findByFarmerIdOrderByCreatedAtDesc(Long farmerId);
    List<Payment> findByBuyerIdOrderByCreatedAtDesc(Long buyerId);
    List<Payment> findByOrderIdOrderByCreatedAtDesc(Long orderId);
    Optional<Payment> findByPaymentReference(String paymentReference);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.id = :id")
    Optional<Payment> findByIdForUpdate(@Param("id") Long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.paymentReference = :paymentReference")
    Optional<Payment> findByPaymentReferenceForUpdate(@Param("paymentReference") String paymentReference);
    Optional<Payment> findByIdempotencyKey(String idempotencyKey);
    Optional<Payment> findByGatewayOrderRef(String gatewayOrderRef);
    Optional<Payment> findByGatewayPaymentRef(String gatewayPaymentRef);
}
