package com.kisannexus.supply;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LocationEvidenceRepository extends JpaRepository<LocationEvidence, Long> {

    List<LocationEvidence> findBySupplyListingIdOrderByServerReceivedAtDesc(Long supplyListingId);

    boolean existsBySupplyListingId(Long supplyListingId);
}
