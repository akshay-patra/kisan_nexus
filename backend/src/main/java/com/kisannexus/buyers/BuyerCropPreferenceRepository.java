package com.kisannexus.buyers;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BuyerCropPreferenceRepository extends JpaRepository<BuyerCropPreference, Long> {

    List<BuyerCropPreference> findByBuyerIdOrderByCropNameAsc(Long buyerId);

    List<BuyerCropPreference> findByBuyerIdIn(List<Long> buyerIds);
}
