package com.kisannexus.logistics;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrderQualityInspectionRepository extends JpaRepository<OrderQualityInspection, Long> {
    List<OrderQualityInspection> findByOrderItemOrderIdOrderByInspectedAtDesc(Long orderId);
    Optional<OrderQualityInspection> findByIdAndOrderItemOrderId(Long id, Long orderId);
}
