package com.kisannexus.buyers;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BuyerSavedSupplyRepository extends JpaRepository<BuyerSavedSupply, Long> {

    List<BuyerSavedSupply> findByBuyerIdOrderByCreatedAtDesc(Long buyerId);

    Optional<BuyerSavedSupply> findByBuyerIdAndSupplyListingId(Long buyerId, Long supplyListingId);

    boolean existsByBuyerIdAndSupplyListingId(Long buyerId, Long supplyListingId);

    void deleteByBuyerIdAndSupplyListingId(Long buyerId, Long supplyListingId);
}
