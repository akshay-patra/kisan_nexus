package com.kisannexus.supply;

import org.springframework.data.jpa.repository.JpaRepository;

import com.kisannexus.common.enums.InspectionStatus;

import java.util.List;

public interface QualityInspectionRepository extends JpaRepository<QualityInspection, Long> {

    List<QualityInspection> findBySupplyListingIdOrderByCreatedAtDesc(Long supplyListingId);

    boolean existsBySupplyListingIdAndInspectionStatus(Long supplyListingId, InspectionStatus inspectionStatus);
}
