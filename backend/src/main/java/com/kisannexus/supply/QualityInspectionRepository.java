package com.kisannexus.supply;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QualityInspectionRepository extends JpaRepository<QualityInspection, Long> {

    List<QualityInspection> findBySupplyListingIdOrderByCreatedAtDesc(Long supplyListingId);
}
