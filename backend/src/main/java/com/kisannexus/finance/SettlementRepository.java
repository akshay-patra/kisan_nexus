package com.kisannexus.finance;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SettlementRepository extends JpaRepository<Settlement, Long> {
    List<Settlement> findByFarmerIdOrderByCreatedAtDesc(Long farmerId);
    Optional<Settlement> findByIdAndFarmerId(Long id, Long farmerId);
    Optional<Settlement> findByIdempotencyKey(String idempotencyKey);
}
