package com.kisannexus.supply;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SupplyStatusHistoryRepository extends JpaRepository<SupplyStatusHistory, Long> {

    List<SupplyStatusHistory> findBySupplyListingIdOrderByChangedAtDesc(Long supplyListingId);

    List<SupplyStatusHistory> findBySupplyListingFarmerIdOrderByChangedAtDesc(Long farmerId);
}
