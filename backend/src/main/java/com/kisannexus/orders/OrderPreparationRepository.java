package com.kisannexus.orders;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrderPreparationRepository extends JpaRepository<OrderPreparation, Long> {

    Optional<OrderPreparation> findByOrderIdAndFarmerId(Long orderId, Long farmerId);

    List<OrderPreparation> findByOrderId(Long orderId);

    List<OrderPreparation> findByFarmerIdOrderByUpdatedAtDesc(Long farmerId);
}
