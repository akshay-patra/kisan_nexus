package com.kisannexus.buyers;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BuyerPreferredSupplierRepository extends JpaRepository<BuyerPreferredSupplier, Long> {
    List<BuyerPreferredSupplier> findByBuyerIdOrderByCreatedAtDesc(Long buyerId);
    Optional<BuyerPreferredSupplier> findByBuyerIdAndFarmerId(Long buyerId, Long farmerId);
    boolean existsByBuyerIdAndFarmerId(Long buyerId, Long farmerId);
    void deleteByBuyerIdAndFarmerId(Long buyerId, Long farmerId);
}
